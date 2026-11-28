package com.example.blog.service;

import com.example.blog.common.PageResult;
import com.example.blog.dto.response.CommentVO;

public interface CommentService {

    /** 发表评论，返回评论 id */
    Long create(Long articleId, String content);

    /** 删除评论：评论人本人或文章作者均可 */
    void delete(Long articleId, Long commentId);

    /** 某文章的评论列表（公开，分页，时间正序） */
    PageResult<CommentVO> listByArticle(Long articleId, long page, long size);
}
