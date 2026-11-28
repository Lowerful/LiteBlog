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
 */
@RestController
@RequestMapping("/api/tags")
@RequiredArgsConstructor
public class TagController {

    private final TagService tagService;

    @GetMapping
    public Result<List<TagVO>> list() {
        return Result.ok(tagService.listAll());
    }
}
