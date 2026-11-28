package com.example.blog.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 评论。
 *
 * articleAuthorId 同 Tag.articleId 的思路：comment 表没有这一列，
 * 只在 findById 连表查询时填充——删除评论需要"文章作者也可以删"的规则，
 * 一次 JOIN 把判定需要的两个 userId 都查出来，避免查两次。
 */
@Data
public class Comment {

    private Long id;
    private Long articleId;
    private Long userId;
    private String content;
    private LocalDateTime createdAt;

    /** 非本表字段：findById 连表查询时填充，值为该评论所属文章的作者 id */
    private Long articleAuthorId;
}
