package com.example.blog.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 标签。
 *
 * 注意 articleId 字段：tag 表本身没有这一列，它只在
 * TagMapper.selectByArticleIds（连表查询"一批文章各自的标签"）时被填充，
 * 用于在内存里按文章分组。实体类承载"查询导向"的临时字段是 MyBatis 项目的常见做法。
 */
@Data
public class Tag {

    private Long id;
    private String name;
    private LocalDateTime createdAt;

    /** 非本表字段：selectByArticleIds 连表查询时填充 */
    private Long articleId;
}
