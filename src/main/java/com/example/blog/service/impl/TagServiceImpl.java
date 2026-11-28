package com.example.blog.service.impl;

import com.example.blog.common.ResultCode;
import com.example.blog.dto.response.TagVO;
import com.example.blog.entity.Article;
import com.example.blog.entity.Tag;
import com.example.blog.exception.BusinessException;
import com.example.blog.mapper.ArticleMapper;
import com.example.blog.mapper.TagMapper;
import com.example.blog.service.TagService;
import com.example.blog.util.UserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 标签业务。setArticleTags 是全项目第一个 @Transactional 方法——
 * 项目里"一个方法需要多次写数据库"的地方目前只有它。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TagServiceImpl implements TagService {

    private final TagMapper tagMapper;
    /** 归属校验需要查文章——跨模块读别人的表，注入对应 Mapper 即可，不必绕道 ArticleService */
    private final ArticleMapper articleMapper;

    /**
     * 整体替换文章的标签。执行序列：
     *   ① 删除旧关联  ② 新标签 INSERT IGNORE 落库  ③ 回查拿 id  ④ 批量建关联
     *
     * 为什么需要 @Transactional：①②③④ 是四条独立 SQL。假如 ④ 因外键冲突失败，
     * 没有事务的话 ① 已经提交——文章的旧标签丢了，新标签又没建上，数据处于半完成状态。
     * 事务把它们捆成一个原子单元：要么四步全成功，要么像没发生过一样。
     *
     * 机制复习（第 4 步讲过的"代理"）：调用方拿到的 tagService 是 Spring 生成的代理对象，
     * 代理在进入真正方法前向事务管理器申请"开启事务"（底层是 Hikari 连接上
     * SET autocommit=0），方法正常返回就 commit，抛 RuntimeException 就 rollback。
     */
    @Override
    @Transactional
    public void setArticleTags(Long articleId, List<String> tagNames) {
        requireOwnedArticle(articleId);

        List<String> names = tagNames == null ? List.of() : tagNames.stream()
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .limit(10)
                .toList();

        tagMapper.deleteByArticleId(articleId);                     // ①
        if (names.isEmpty()) {
            log.info("article tags cleared, articleId={}", articleId);
            return;                                                 // 空列表 = 只清空标签
        }
        tagMapper.insertIgnoreBatch(names);                         // ② 幂等创建，已存在的跳过
        List<Long> tagIds = tagMapper.selectByNames(names).stream() // ③ IGNORE 不回填 id，统一回查
                .map(Tag::getId)
                .toList();
        tagMapper.insertArticleTags(articleId, tagIds);             // ④
        log.info("article tags set, articleId={}, tags={}", articleId, names);
    }

    @Override
    public List<TagVO> listAll() {
        return tagMapper.selectAllWithCount();
    }

    /** 与 ArticleServiceImpl 的同名私有方法同理：404 先于 403，防止泄露资源存在性 */
    private void requireOwnedArticle(Long articleId) {
        Article article = articleMapper.findById(articleId);
        if (article == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "文章不存在");
        }
        Long current = UserContext.requireUserId();
        if (!current.equals(article.getUserId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只能操作自己的文章");
        }
    }
}
