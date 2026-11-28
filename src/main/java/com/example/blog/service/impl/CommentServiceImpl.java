package com.example.blog.service.impl;

import com.example.blog.common.PageResult;
import com.example.blog.common.ResultCode;
import com.example.blog.entity.Article;
import com.example.blog.entity.Comment;
import com.example.blog.dto.response.CommentVO;
import com.example.blog.exception.BusinessException;
import com.example.blog.mapper.ArticleMapper;
import com.example.blog.mapper.CommentMapper;
import com.example.blog.service.CommentService;
import com.example.blog.util.UserContext;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class CommentServiceImpl implements CommentService {

    private final CommentMapper commentMapper;
    private final ArticleMapper articleMapper;

    @Override
    public Long create(Long articleId, String content) {
        Article article = requireVisibleArticle(articleId);
        Comment comment = new Comment();
        comment.setArticleId(articleId);
        comment.setUserId(UserContext.requireUserId());
        comment.setContent(content.trim());
        commentMapper.insert(comment);
        log.info("comment created, id={}, articleId={}, userId={}",
                comment.getId(), articleId, comment.getUserId());
        return comment.getId();
    }

    /**
     * 删除权限是"双主体"：评论人本人可以删（撤回自己的话），
     * 文章作者也可以删（管理自己页面的内容）——这是评论区产品的通用规则。
     */
    @Override
    public void delete(Long articleId, Long commentId) {
        requireVisibleArticle(articleId);
        Comment comment = commentMapper.findById(commentId);
        // 双重 404：评论不存在，或者存在但不属于这篇文章（防止拿着别的文章下的
        // 评论 id 来这篇文章的路由删除——路径与资源必须一致）
        if (comment == null || !comment.getArticleId().equals(articleId)) {
            throw new BusinessException(ResultCode.NOT_FOUND, "评论不存在");
        }
        Long current = UserContext.requireUserId();
        boolean isCommenter = current.equals(comment.getUserId());
        boolean isArticleAuthor = current.equals(comment.getArticleAuthorId());
        if (!isCommenter && !isArticleAuthor) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只能删除自己的评论");
        }
        commentMapper.deleteById(commentId);
        log.info("comment deleted, id={}, articleId={}, by={}", commentId, articleId, current);
    }

    @Override
    public PageResult<CommentVO> listByArticle(Long articleId, long page, long size) {
        requireVisibleArticle(articleId);
        PageHelper.startPage((int) page, (int) size);
        List<CommentVO> rows = commentMapper.selectPageByArticleId(articleId);
        PageInfo<CommentVO> pageInfo = new PageInfo<>(rows);
        return PageResult.of(pageInfo.getTotal(), page, size, rows);
    }

    /**
     * 可见性与文章详情的规则保持一致：
     * 已发布 → 人人可见；草稿 → 仅作者可见，且对其他人一律 404（不泄露存在性）。
     * 能看到文章，才能看/发评论——游客永远无法通过评论接口探测草稿的存在。
     */
    private Article requireVisibleArticle(Long articleId) {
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
        return article;
    }
}
