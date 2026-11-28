package com.example.blog.service;

import com.example.blog.common.ResultCode;
import com.example.blog.entity.Article;
import com.example.blog.entity.Comment;
import com.example.blog.exception.BusinessException;
import com.example.blog.mapper.ArticleMapper;
import com.example.blog.mapper.CommentMapper;
import com.example.blog.service.impl.CommentServiceImpl;
import com.example.blog.util.UserContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 评论服务的单元测试：可见性规则（草稿）与双主体删除权限是重点。
 */
@ExtendWith(MockitoExtension.class)
class CommentServiceTest {

    @Mock
    private CommentMapper commentMapper;
    @Mock
    private ArticleMapper articleMapper;

    private CommentService commentService;

    @BeforeEach
    void setUp() {
        commentService = new CommentServiceImpl(commentMapper, articleMapper);
        UserContext.setUserId(2L); // 默认以 userId=2（评论人）的身份操作
    }

    @AfterEach
    void cleanUp() {
        UserContext.clear();
    }

    private Article publishedArticle() {
        Article article = new Article();
        article.setId(100L);
        article.setUserId(1L); // 文章作者是 1
        article.setStatus("published");
        return article;
    }

    private Comment commentUnder(long articleId, long commenterId, long articleAuthorId) {
        Comment comment = new Comment();
        comment.setId(9L);
        comment.setArticleId(articleId);
        comment.setUserId(commenterId);
        comment.setContent("hello");
        comment.setArticleAuthorId(articleAuthorId);
        return comment;
    }

    @Test
    @DisplayName("文章不存在：404，不插入评论")
    void createShouldRejectMissingArticle() {
        when(articleMapper.findById(999L)).thenReturn(null);

        BusinessException e = assertThrows(BusinessException.class,
                () -> commentService.create(999L, "hi"));

        assertEquals(ResultCode.NOT_FOUND.getCode(), e.getResultCode().getCode());
        verify(commentMapper, never()).insert(any());
    }

    @Test
    @DisplayName("他人的草稿：404（不泄露草稿存在性），不能评论")
    void createShouldHideOthersDraft() {
        Article draft = publishedArticle();
        draft.setStatus("draft");
        when(articleMapper.findById(100L)).thenReturn(draft);

        BusinessException e = assertThrows(BusinessException.class,
                () -> commentService.create(100L, "hi"));

        assertEquals(ResultCode.NOT_FOUND.getCode(), e.getResultCode().getCode());
        verify(commentMapper, never()).insert(any());
    }

    @Test
    @DisplayName("发表评论成功：归属文章与当前用户，内容已 trim")
    void createShouldAttachArticleAndUser() {
        when(articleMapper.findById(100L)).thenReturn(publishedArticle());

        commentService.create(100L, "  好文章  ");

        ArgumentCaptor<Comment> captor = ArgumentCaptor.forClass(Comment.class);
        verify(commentMapper).insert(captor.capture());
        Comment inserted = captor.getValue();
        assertEquals(100L, inserted.getArticleId());
        assertEquals(2L, inserted.getUserId());
        assertEquals("好文章", inserted.getContent());
    }

    @Test
    @DisplayName("评论人本人可删除")
    void deleteShouldAllowCommenter() {
        when(articleMapper.findById(100L)).thenReturn(publishedArticle());
        when(commentMapper.findById(9L)).thenReturn(commentUnder(100L, 2L, 1L));

        commentService.delete(100L, 9L);

        verify(commentMapper).deleteById(9L);
    }

    @Test
    @DisplayName("文章作者可删除他人评论")
    void deleteShouldAllowArticleAuthor() {
        UserContext.setUserId(1L); // 切换成文章作者
        when(articleMapper.findById(100L)).thenReturn(publishedArticle());
        when(commentMapper.findById(9L)).thenReturn(commentUnder(100L, 2L, 1L));

        commentService.delete(100L, 9L);

        verify(commentMapper).deleteById(9L);
    }

    @Test
    @DisplayName("无关第三人：403，不删除")
    void deleteShouldRejectStranger() {
        UserContext.setUserId(3L);
        when(articleMapper.findById(100L)).thenReturn(publishedArticle());
        when(commentMapper.findById(9L)).thenReturn(commentUnder(100L, 2L, 1L));

        BusinessException e = assertThrows(BusinessException.class,
                () -> commentService.delete(100L, 9L));

        assertEquals(ResultCode.FORBIDDEN.getCode(), e.getResultCode().getCode());
        verify(commentMapper, never()).deleteById(any());
    }

    @Test
    @DisplayName("评论存在但不属于该文章路径：404（路径与资源必须一致）")
    void deleteShouldRejectCommentUnderAnotherArticle() {
        when(articleMapper.findById(100L)).thenReturn(publishedArticle());
        when(commentMapper.findById(9L)).thenReturn(commentUnder(200L, 2L, 3L));

        BusinessException e = assertThrows(BusinessException.class,
                () -> commentService.delete(100L, 9L));

        assertEquals(ResultCode.NOT_FOUND.getCode(), e.getResultCode().getCode());
        verify(commentMapper, never()).deleteById(any());
    }
}
