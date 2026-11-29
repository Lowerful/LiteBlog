package com.example.blog.controller;

import com.example.blog.common.PageResult;
import com.example.blog.common.Result;
import com.example.blog.dto.request.ArticleQueryRequest;
import com.example.blog.dto.request.ArticleSaveRequest;
import com.example.blog.dto.request.ArticleTagRequest;
import com.example.blog.dto.response.ArticleListVO;
import com.example.blog.dto.response.ArticleVO;
import com.example.blog.service.ArticleService;
import com.example.blog.service.LikeService;
import com.example.blog.service.TagService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 文章接口——RESTful 语义第一次完整出场：
 *
 * POST   /api/articles       创建
 * PUT    /api/articles/{id}  全量更新（@PathVariable 首次实战）
 * DELETE /api/articles/{id}  删除
 * GET    /api/articles/{id}  详情（公开，无 token 也可访问）
 * GET    /api/articles       分页列表（公开，@RequestParam 式的查询参数首次实战）
 *
 * 注意：写操作不需要在参数里传 userId——它来自 UserContext（第 3 步的成果）。
 */
@Tag(name = "文章", description = "文章 CRUD、点赞与标签设置；草稿对陌生人返回 404")
@RestController
@RequestMapping("/api/articles")
@RequiredArgsConstructor
public class ArticleController {

    private final ArticleService articleService;
    private final TagService tagService;
    private final LikeService likeService;

    @Operation(summary = "创建文章", description = "需要登录；status 可选 draft/published，默认 published")
    @PostMapping
    public Result<Long> create(@Valid @RequestBody ArticleSaveRequest request) {
        return Result.ok(articleService.create(request));
    }

    @Operation(summary = "更新文章", description = "全量替换，仅作者可操作")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody ArticleSaveRequest request) {
        articleService.update(id, request);
        return Result.ok();
    }

    @Operation(summary = "删除文章", description = "仅作者可操作；评论/点赞/标签关联由数据库级联清理")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        articleService.delete(id);
        return Result.ok();
    }

    /**
     * 设置文章标签（整体替换）。标签是文章的子资源，RESTful 用
     * PUT /api/articles/{id}/tags 表达"把这篇文章的标签集合替换成请求体里的列表"。
     * 权限校验（仅作者）在 TagService 里做，Controller 不掺和业务规则。
     */
    @Operation(summary = "设置文章标签", description = "整体替换标签集合，仅作者可操作")
    @PutMapping("/{id}/tags")
    public Result<Void> setTags(@PathVariable Long id, @Valid @RequestBody ArticleTagRequest request) {
        tagService.setArticleTags(id, request.getTags());
        return Result.ok();
    }

    /**
     * 点赞 / 取消点赞。用 POST/DELETE 两个独立接口而不是一个 toggle：
     * 显式语义让前端不用先查状态，重复点击由数据库唯一键幂等兜底（返回 409）
     */
    @Operation(summary = "点赞", description = "需要登录；重复点赞返回 409")
    @PostMapping("/{id}/like")
    public Result<Void> like(@PathVariable Long id) {
        likeService.like(id);
        return Result.ok();
    }

    @Operation(summary = "取消点赞", description = "需要登录；未点赞时返回 409")
    @DeleteMapping("/{id}/like")
    public Result<Void> unlike(@PathVariable Long id) {
        likeService.unlike(id);
        return Result.ok();
    }

    @Operation(summary = "文章详情", description = "公开接口；含点赞数与'我是否赞过'；草稿仅作者可见，他人访问返回 404")
    @GetMapping("/{id}")
    public Result<ArticleVO> detail(@PathVariable Long id) {
        return Result.ok(articleService.detail(id));
    }

    @Operation(summary = "文章列表", description = "公开接口，分页返回；支持按状态筛选")
    @GetMapping
    public Result<PageResult<ArticleListVO>> list(@Valid ArticleQueryRequest query) {
        // GET 没有请求体：query 参数由 Spring 按 ?page=1&size=10 绑定到对象字段上
        return Result.ok(articleService.list(query));
    }
}
