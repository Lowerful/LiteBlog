package com.example.blog.controller;

import com.example.blog.common.Result;
import com.example.blog.dto.response.TagVO;
import com.example.blog.service.TagService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 标签接口（公开）：GET /api/tags，返回全部标签及各自的文章数。
 *
 * "设置文章标签"不在这里——标签是文章的子资源，
 * 对应 PUT /api/articles/{id}/tags（见 ArticleController）。
 *
 * 注意：这里不 import swagger 的 @Tag 而是用全限定名——它的类名 Tag
 * 与本项目语义里的"标签文章实体 Tag"撞名，全限定名内联可读性反而更好。
 */
@io.swagger.v3.oas.annotations.tags.Tag(name = "标签", description = "公开的标签云数据")
@RestController
@RequestMapping("/api/tags")
@RequiredArgsConstructor
public class TagController {

    private final TagService tagService;

    @io.swagger.v3.oas.annotations.Operation(summary = "全部标签", description = "返回所有标签及各自关联的文章数")
    @GetMapping
    public Result<List<TagVO>> list() {
        return Result.ok(tagService.listAll());
    }
}
