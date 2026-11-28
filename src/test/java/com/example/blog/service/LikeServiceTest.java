package com.example.blog.service;

import com.example.blog.common.ResultCode;
import com.example.blog.entity.Article;
import com.example.blog.exception.BusinessException;
import com.example.blog.mapper.ArticleLikeMapper;
import com.example.blog.mapper.ArticleMapper;
import com.example.blog.service.impl.LikeServiceImpl;
import com.example.blog.util.UserContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 点赞服务的单元测试。重点验证四个模式的代码实现：
 * 先库后缓存的写序、重复点赞幂等、Cache-Aside 回源重建、游客恒 false。
 */
@ExtendWith(MockitoExtension.class)
class LikeServiceTest {

    private static final String KEY = "like:article:100";

    @Mock
    private ArticleLikeMapper likeMapper;
    @Mock
    private ArticleMapper articleMapper;
    @Mock
    private StringRedisTemplate redis;
    @Mock
    private SetOperations<String, String> setOps;

    private LikeService likeService;

    @BeforeEach
    void setUp() {
        likeService = new LikeServiceImpl(likeMapper, articleMapper, redis);
        UserContext.setUserId(2L);
    }

    @AfterEach
    void cleanUp() {
        UserContext.clear();
    }

    private Article publishedArticle() {
        Article article = new Article();
        article.setId(100L);
        article.setUserId(1L);
        article.setStatus("published");
        return article;
    }

    @Test
    @DisplayName("点赞成功：先插库再写缓存，顺序不可乱（先库后缓存）")
    void likeShouldInsertDbBeforeCache() {
        when(articleMapper.findById(100L)).thenReturn(publishedArticle());
        when(likeMapper.insert(100L, 2L)).thenReturn(1);
        when(redis.opsForSet()).thenReturn(setOps);

        likeService.like(100L);

        InOrder order = inOrder(likeMapper, setOps);
        order.verify(likeMapper).insert(100L, 2L);
        order.verify(setOps).add(KEY, "2");
    }

    @Test
    @DisplayName("重复点赞：INSERT IGNORE 返回 0 行 → 409，且不碰缓存")
    void likeShouldRejectDuplicate() {
        when(articleMapper.findById(100L)).thenReturn(publishedArticle());
        when(likeMapper.insert(100L, 2L)).thenReturn(0);

        BusinessException e = assertThrows(BusinessException.class, () -> likeService.like(100L));

        assertEquals(ResultCode.CONFLICT.getCode(), e.getResultCode().getCode());
        verify(redis, never()).opsForSet();
    }

    @Test
    @DisplayName("他人的草稿不可点赞：404")
    void likeShouldHideOthersDraft() {
        Article draft = publishedArticle();
        draft.setStatus("draft");
        when(articleMapper.findById(100L)).thenReturn(draft);

        BusinessException e = assertThrows(BusinessException.class, () -> likeService.like(100L));

        assertEquals(ResultCode.NOT_FOUND.getCode(), e.getResultCode().getCode());
        verify(likeMapper, never()).insert(any(), any());
    }

    @Test
    @DisplayName("取消未点过的赞：409")
    void unlikeShouldRejectWhenNotLiked() {
        when(articleMapper.findById(100L)).thenReturn(publishedArticle());
        when(likeMapper.delete(100L, 2L)).thenReturn(0);

        BusinessException e = assertThrows(BusinessException.class, () -> likeService.unlike(100L));

        assertEquals(ResultCode.CONFLICT.getCode(), e.getResultCode().getCode());
    }

    @Test
    @DisplayName("点赞数：缓存命中直接返回 SCARD，不查数据库")
    void likesCountShouldReadFromCacheWhenHit() {
        when(redis.hasKey(KEY)).thenReturn(true);
        when(redis.opsForSet()).thenReturn(setOps);
        when(setOps.size(KEY)).thenReturn(3L);

        assertEquals(3L, likeService.likesCount(100L));

        verify(likeMapper, never()).selectUserIdsByArticleId(any());
    }

    @Test
    @DisplayName("点赞数：未命中回源 DB，回填缓存并设置过期时间（Cache-Aside）")
    void likesCountShouldRebuildCacheOnMiss() {
        when(redis.hasKey(KEY)).thenReturn(false);
        when(likeMapper.selectUserIdsByArticleId(100L)).thenReturn(List.of(2L, 3L));
        when(redis.opsForSet()).thenReturn(setOps);

        assertEquals(2L, likeService.likesCount(100L));

        verify(setOps).add(KEY, "2", "3");
        verify(redis).expire(anyString(), any(Duration.class));
    }

    @Test
    @DisplayName("0 赞的文章也回填空缓存（防穿透）：TTL 照设，下次读不再打库")
    void likesCountShouldCacheEmptyResult() {
        when(redis.hasKey(KEY)).thenReturn(false);
        when(likeMapper.selectUserIdsByArticleId(100L)).thenReturn(List.of());

        assertEquals(0L, likeService.likesCount(100L));

        verify(setOps, never()).add(anyString(), any(String[].class));
        verify(redis).expire(anyString(), any(Duration.class));
    }

    @Test
    @DisplayName("likedByMe：游客（userId 为 null）恒为 false，且不产生任何查询")
    void likedByMeShouldBeFalseForGuest() {
        assertFalse(likeService.likedByMe(100L, null));

        verify(redis, never()).hasKey(anyString());
        verify(likeMapper, never()).selectUserIdsByArticleId(any());
    }

    @Test
    @DisplayName("likedByMe：缓存命中走 SISMEMBER")
    void likedByMeShouldUseSetMembership() {
        when(redis.hasKey(KEY)).thenReturn(true);
        when(redis.opsForSet()).thenReturn(setOps);
        when(setOps.isMember(KEY, "2")).thenReturn(true);

        assertTrue(likeService.likedByMe(100L, 2L));
    }
}
