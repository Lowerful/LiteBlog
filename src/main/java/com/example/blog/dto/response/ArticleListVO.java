package com.example.blog.dto.response;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 文章列表条目。刻意不带 content——正文可能几万字，
 * 列表页一页 10 条就是把几十万字拉给浏览器，纯浪费带宽。
 * "列表 VO 和详情 VO 分开"是接口设计的默认姿势。
 */
@Data
public class ArticleListVO {

    private Long id;
    private String title;
    private String summary;
    private Long views;
    private Long authorId;
    private String authorNickname;
    private LocalDateTime createdAt;

    /** 标签名列表。由 Service 批量查询后在内存里拼装（一次 IN 查询，避免 N+1） */
    private List<String> tags;
}
