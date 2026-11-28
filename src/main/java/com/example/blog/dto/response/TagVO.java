package com.example.blog.dto.response;

import lombok.Builder;
import lombok.Getter;

/**
 * 标签（带文章计数）。列表页的"标签云"用它：name + 多少篇文章。
 */
@Getter
@Builder
public class TagVO {

    private final Long id;
    private final String name;

    /** 打了该标签的已发布文章数（LEFT JOIN + COUNT，无文章时为 0） */
    private final Long articleCount;
}
