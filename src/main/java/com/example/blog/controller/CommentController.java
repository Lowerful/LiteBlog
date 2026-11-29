package com.example.blog.controller;

import com.example.blog.common.PageResult;
import com.example.blog.common.Result;
import com.example.blog.dto.request.CommentCreateRequest;
import com.example.blog.dto.response.CommentVO;
import com.example.blog.service.CommentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "评论", description = "文章的子资源，嵌套路由自带归属上下文")
@Validated
@RestController
@RequestMapping("/api/articles/{articleId}/comments")
@RequiredArgsConstructor
public class CommentController {

    private final CommentService commentService;

    @Operation(summary = "发表评论", description = "需要登录；正文 1-500 字")
    @PostMapping
    public Result<Long> create(@PathVariable Long articleId,
                               @Valid @RequestBody CommentCreateRequest request) {
        return Result.ok(commentService.create(articleId, request.getContent()));
    }

    @Operation(summary = "评论列表", description = "公开接口，分页返回；仅评论作者和文章作者可看删除入口")
    @GetMapping
    public Result<PageResult<CommentVO>> list(
            @PathVariable Long articleId,
            @RequestParam(defaultValue = "1") @Min(value = 1, message = "页码最小为 1") long page,
            @RequestParam(defaultValue = "10") @Min(value = 1) @Max(value = 50, message = "每页最多 50 条") long size) {
        // 散装参数上的校验注解 → 校验失败抛 HandlerMethodValidationException（第 1 步已接住）
        return Result.ok(commentService.listByArticle(articleId, page, size));
    }

    @Operation(summary = "删除评论", description = "仅评论作者或文章作者可删除")
    @DeleteMapping("/{commentId}")
    public Result<Void> delete(@PathVariable Long articleId, @PathVariable Long commentId) {
        commentService.delete(articleId, commentId);
        return Result.ok();
    }
}
