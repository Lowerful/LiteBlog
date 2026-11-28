package com.example.blog.service;

import com.example.blog.common.ResultCode;
import com.example.blog.entity.Article;
import com.example.blog.entity.Tag;
import com.example.blog.exception.BusinessException;
import com.example.blog.mapper.ArticleMapper;
import com.example.blog.mapper.TagMapper;
import com.example.blog.service.impl.TagServiceImpl;
import com.example.blog.util.UserContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 标签服务的单元测试。重点验证三件事：
 * 权限判定、多步写的调用序列（顺序本身就是业务正确性的一部分）、参数清洗。
 */
@ExtendWith(MockitoExtension.class)
class TagServiceTest {

    @Mock
    private ArticleMapper articleMapper;
    @Mock
    private TagMapper tagMapper;

    private TagService tagService;

    @BeforeEach
    void setUp() {
        tagService = new TagServiceImpl(tagMapper, articleMapper);
        UserContext.setUserId(1L);
    }

    @AfterEach
    void cleanUp() {
        // 测试也走同一条线程，不清会污染下一个测试的身份
        UserContext.clear();
    }

    private Article ownedArticle() {
        Article article = new Article();
        article.setId(100L);
        article.setUserId(1L);
        article.setStatus("published");
        return article;
    }

    private List<Tag> tagsWithIds() {
        Tag java = new Tag();
        java.setId(5L);
        java.setName("java");
        Tag spring = new Tag();
        spring.setId(7L);
        spring.setName("spring");
        return List.of(java, spring);
    }

    @Test
    @DisplayName("文章不存在：404，且不执行任何写操作")
    void setTagsShouldRejectMissingArticle() {
        when(articleMapper.findById(999L)).thenReturn(null);

        BusinessException e = assertThrows(BusinessException.class,
                () -> tagService.setArticleTags(999L, List.of("java")));

        assertEquals(ResultCode.NOT_FOUND.getCode(), e.getResultCode().getCode());
        verify(tagMapper, never()).deleteByArticleId(any());
    }

    @Test
    @DisplayName("不是文章作者：403")
    void setTagsShouldRejectNonOwner() {
        Article article = ownedArticle();
        article.setUserId(2L);
        when(articleMapper.findById(100L)).thenReturn(article);

        BusinessException e = assertThrows(BusinessException.class,
                () -> tagService.setArticleTags(100L, List.of("java")));

        assertEquals(ResultCode.FORBIDDEN.getCode(), e.getResultCode().getCode());
    }

    @Test
    @DisplayName("设置成功：删除旧关联→建标签→回查→建新关联，顺序不可乱")
    void setTagsShouldFollowReplaceSequence() {
        when(articleMapper.findById(100L)).thenReturn(ownedArticle());
        when(tagMapper.selectByNames(List.of("java", "spring"))).thenReturn(tagsWithIds());

        tagService.setArticleTags(100L, List.of("java", "spring"));

        InOrder order = inOrder(tagMapper);
        order.verify(tagMapper).deleteByArticleId(100L);            // 先删旧
        order.verify(tagMapper).insertIgnoreBatch(List.of("java", "spring"));
        order.verify(tagMapper).selectByNames(List.of("java", "spring"));
        order.verify(tagMapper).insertArticleTags(100L, List.of(5L, 7L)); // 后建新
    }

    @Test
    @DisplayName("空列表 = 清空标签：只删旧关联，不建新")
    void setTagsShouldClearWhenEmpty() {
        when(articleMapper.findById(100L)).thenReturn(ownedArticle());

        tagService.setArticleTags(100L, List.of());

        verify(tagMapper).deleteByArticleId(100L);
        verify(tagMapper, never()).insertIgnoreBatch(anyList());
        verify(tagMapper, never()).insertArticleTags(any(), anyList());
    }

    @Test
    @DisplayName("参数清洗：首尾空格去掉、重复项合并")
    void setTagsShouldTrimAndDeduplicate() {
        when(articleMapper.findById(100L)).thenReturn(ownedArticle());
        when(tagMapper.selectByNames(List.of("java", "spring"))).thenReturn(tagsWithIds());

        tagService.setArticleTags(100L, List.of(" java ", "java", "spring"));

        verify(tagMapper).insertIgnoreBatch(List.of("java", "spring"));
    }
}
