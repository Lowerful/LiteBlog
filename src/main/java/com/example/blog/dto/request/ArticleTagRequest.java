package com.example.blog.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 设置文章标签的入参。整体替换语义：请求里的列表就是文章最终的标签集合。
 *
 * List 上的 @Size 限标签个数；泛型参数上的注解（@NotBlank/@Size）
 * 是"容器元素校验"——逐个校验列表里的每个元素，一个不合格整体 400。
 */
@Data
public class ArticleTagRequest {

    @Size(max = 10, message = "一篇文章最多 10 个标签")
    private List<@NotBlank(message = "标签名不能为空") @Size(max = 32, message = "标签名最长 32 字") String> tags = List.of();
}
