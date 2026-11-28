package com.example.blog.service.impl;

import com.example.blog.common.ResultCode;
import com.example.blog.entity.Article;
import com.example.blog.exception.BusinessException;
import com.example.blog.mapper.ArticleLikeMapper;
import com.example.blog.mapper.ArticleMapper;
import com.example.blog.service.LikeService;
import com.example.blog.util.UserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

/**
 * 点赞业务。本类是"Redis 作为缓存"的最小完整样本，四个模式一次讲全：
 *
 * 1.【Cache-Aside 旁路缓存】读路径：先查缓存，未命中 → 查 DB → 回填缓存。
 *    为什么不启动时全量预热？点赞是热数据（每个详情页都要读），按需加载最省
 *
 * 2.【先库后缓存】写路径：先改 DB（事实来源），再同步 Redis。
 *    反过来"先缓存后 DB"的话，另一个读请求会在中间窗口把旧值回填进缓存，
 *    脏数据会一直活到 TTL 过期。顺序错了很难察觉，这里明确写死
 *
 * 3.【防穿透 + 防雪崩】0 赞的文章也缓存一个空 Set（而不是留着 key 不存在），
 *    否则恶意请求可以拿不存在的 id 反复打穿缓存轰炸 DB；回填的 TTL 加随机偏移，
 *    防止同一批 key 同时过期、瞬间全部打到 DB（雪崩）
 *
 * 4.【降级】Redis 挂了服务不能挂：所有 Redis 调用包在 redisCall 里，
 *    异常时回退到 DB 读。代价是 DB 压力瞬间回升，但可用性优先于延迟
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LikeServiceImpl implements LikeService {

    /** Redis Set：like:article:{articleId} → 成员是点赞人的 userId（字符串） */
    private static final String KEY_PREFIX = "like:article:";
    private static final Duration BASE_TTL = Duration.ofMinutes(10);
    private static final long JITTER_MILLIS_MAX = 300_000;

    private final ArticleLikeMapper likeMapper;
    private final ArticleMapper articleMapper;
    /**
     * 用 StringRedisTemplate 而不是 RedisTemplate<Object,Object>：
     * 后者默认 JDK 序列化，存进 Redis 的 key 是乱码字节，redis-cli 里根本没法看。
     * Redis 的数据模型本质就是字符串，手动 toString 是最朴素可靠的方案
     */
    private final StringRedisTemplate redis;

    @Override
    public void like(Long articleId) {
        requireVisibleArticle(articleId);
        Long userId = UserContext.requireUserId();
        int rows = likeMapper.insert(articleId, userId);
        if (rows == 0) {
            // INSERT IGNORE 撞上联合主键：重复点赞。幂等兜底靠数据库，不靠"先查后插"（那有竞态）
            throw new BusinessException(ResultCode.CONFLICT, "已点赞过这篇文章");
        }
        // 先库后缓存。Redis 失败不抛出——DB 已是事实，下次读未命中会自动重建，一致性自愈
        redisCall(() -> redis.opsForSet().add(key(articleId), userId.toString()), 0L);
        log.info("liked, articleId={}, userId={}", articleId, userId);
    }

    @Override
    public void unlike(Long articleId) {
        requireVisibleArticle(articleId);
        Long userId = UserContext.requireUserId();
        int rows = likeMapper.delete(articleId, userId);
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "尚未点赞");
        }
        redisCall(() -> redis.opsForSet().remove(key(articleId), userId.toString()), 0L);
        log.info("unliked, articleId={}, userId={}", articleId, userId);
    }

    @Override
    public long likesCount(Long articleId) {
        // 注意：不能用 SCARD 区分"key 不存在"和"确实 0 个"（两者都返回 0），
        // 所以先 hasKey 判断。缓存了空 Set 之后，这个区分才成立——穿透防护与读路径互为前提
        Boolean cached = redisCall(() -> redis.hasKey(key(articleId)), false);
        if (Boolean.TRUE.equals(cached)) {
            Long size = redisCall(() -> redis.opsForSet().size(key(articleId)), null);
            if (size != null) {
                return size;
            }
        }
        // 未命中：回源 DB 重建（Cache-Aside 的"miss → load → fill"三步）
        List<Long> userIds = likeMapper.selectUserIdsByArticleId(articleId);
        cacheRebuild(articleId, userIds);
        return userIds.size();
    }

    @Override
    public boolean likedByMe(Long articleId, Long userId) {
        if (userId == null) {
            return false;
        }
        Boolean cached = redisCall(() -> redis.hasKey(key(articleId)), false);
        if (Boolean.TRUE.equals(cached)) {
            Boolean member = redisCall(() -> redis.opsForSet().isMember(key(articleId), userId.toString()), null);
            if (member != null) {
                return member;
            }
        }
        List<Long> userIds = likeMapper.selectUserIdsByArticleId(articleId);
        cacheRebuild(articleId, userIds);
        return userIds.contains(userId);
    }

    /** 回填缓存。空列表也要写 key（防空穿透）+ 带随机偏移的 TTL（防雪崩） */
    private void cacheRebuild(Long articleId, List<Long> userIds) {
        redisCall(() -> {
            String key = key(articleId);
            if (!userIds.isEmpty()) {
                redis.opsForSet().add(key, userIds.stream().map(String::valueOf).toArray(String[]::new));
            }
            redis.expire(key, BASE_TTL.plusMillis(ThreadLocalRandom.current().nextLong(0, JITTER_MILLIS_MAX)));
            return true;
        }, false);
    }

    /** Redis 调用的统一降级出口：任何 Redis 故障都退化为"没有缓存"状态，DB 兜底 */
    private <T> T redisCall(Supplier<T> action, T fallback) {
        try {
            return action.get();
        } catch (DataAccessException e) {
            log.warn("Redis 调用失败，降级读库: {}", e.getMessage());
            return fallback;
        }
    }

    /** 可见性规则与评论模块一致：已发布人人可见，草稿仅作者（对他人一律 404） */
    private void requireVisibleArticle(Long articleId) {
        Article article = articleMapper.findById(articleId);
        if (article == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "文章不存在");
        }
        if ("draft".equals(article.getStatus())) {
            Long current = UserContext.getUserId();
            if (current == null || !current.equals(article.getUserId())) {
                throw new BusinessException(ResultCode.NOT_FOUND, "文章不存在");
            }
        }
    }

    private String key(Long articleId) {
        return KEY_PREFIX + articleId;
    }
}
