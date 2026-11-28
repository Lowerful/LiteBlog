package com.example.blog.dto.response;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 文章详情。由 Mapper 连表查询产出（含作者昵称），Service 补充 tags。
 *
 * 用可变 POJO（无参构造 + setter）而不是 @Builder 全 final 字段的历史教训：
 * MyBatis 对没有默认构造器的类走"构造器自动映射"（按列名对构造参数），
 * 全参构造器的参数个数必须和结果集列数严格一致——第 5 步往 VO 里加 tags
 * 字段后构造器变成 11 参、SQL 只有 10 列，映射直接失败。
 * 可变 POJO 走 setter 映射，加字段不影响既有列，对扩展友好。
 */
@Data
public class ArticleVO {

    private Long id;
    private String title;
    private String summary;
    private String content;
    private String status;
    private Long views;
    private Long authorId;
    private String authorNickname;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /** 标签名列表。Mapper 查询不含此列（无对应数据库字段），始终由 Service 填充 */
    private List<String> tags;

    /** 点赞数。来自 Redis（Cache-Aside，未命中回源 DB 重建） */
    private Long likes;

    /** 当前登录用户是否点过赞。游客恒为 false——"个性化字段"依赖身份装配 */
    private Boolean likedByMe;
}
