package com.example.blog.controller;

import com.example.blog.common.PageResult;
import com.example.blog.common.Result;
import com.example.blog.dto.request.CommentCreateRequest;
import com.example.blog.dto.response.CommentVO;
import com.example.blog.service.CommentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 评论接口。评论是文章的子资源，RESTful 用嵌套路由表达从属关系：
 *
 * POST   /api/articles/{articleId}/comments            发表评论
 * GET    /api/articles/{articleId}/comments            评论列表（公开，分页）
 * DELETE /api/articles/{articleId}/comments/{commentId} 删除评论
 *
 * commentId 放在二级路径里，URL 自带"这条评论属于哪篇文章"的上下文——
 * 删除时校验两者匹配，防止跨文章的 id 误操作。
 */
@Validated
@RestController
@RequestMapping("/api/articles/{articleId}/comments")
@RequiredArgsConstructor
public class CommentController {

    private final CommentService commentService;

    @PostMapping
    public Result<Long> create(@PathVariable Long articleId,
                               @Valid @RequestBody CommentCreateRequest request) {
        return Result.ok(commentService.create(articleId, request.getContent()));
    }

    @GetMapping
    public Result<PageResult<CommentVO>> list(
            @PathVariable Long articleId,
            @RequestParam(defaultValue = "1") @Min(value = 1, message = "页码最小为 1") long page,
            @RequestParam(defaultValue = "10") @Min(value = 1) @Max(value = 50, message = "每页最多 50 条") long size) {
        // 散装参数上的校验注解 → 校验失败抛 HandlerMethodValidationException（第 1 步已接住）
        return Result.ok(commentService.listByArticle(articleId, page, size));
    }

    @DeleteMapping("/{commentId}")
    public Result<Void> delete(@PathVariable Long articleId, @PathVariable Long commentId) {
        commentService.delete(articleId, commentId);
        return Result.ok();
    }
}
