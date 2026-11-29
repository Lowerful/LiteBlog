package com.example.blog.controller;

import com.example.blog.common.PageResult;
import com.example.blog.common.ResultCode;
import com.example.blog.dto.request.ArticleSaveRequest;
import com.example.blog.dto.response.ArticleVO;
import com.example.blog.exception.BusinessException;
import com.example.blog.interceptor.LoginInterceptor;
import com.example.blog.service.ArticleService;
import com.example.blog.service.LikeService;
import com.example.blog.service.TagService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 文章接口的 Web 层切片测试：验证路由、参数绑定、校验与异常翻译的完整链路。
 * 三个 Service 全部 mock——本层只关心"HTTP 请求怎么变成方法调用、结果怎么变回 HTTP 响应"。
 */
@WebMvcTest(ArticleController.class)
class ArticleControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ArticleService articleService;

    @MockitoBean
    private TagService tagService;

    @MockitoBean
    private LikeService likeService;

    @MockitoBean
    private LoginInterceptor loginInterceptor;

    @BeforeEach
    void passInterceptor() {
        lenient().when(loginInterceptor.preHandle(any(HttpServletRequest.class),
                        any(HttpServletResponse.class), any()))
                .thenReturn(true);
    }

    @Test
    void 创建文章成功返回自增id() throws Exception {
        when(articleService.create(any(ArticleSaveRequest.class))).thenReturn(42L);

        mockMvc.perform(post("/api/articles")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"title": "第一篇", "content": "正文内容", "status": "published"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data").value(42));
    }

    @Test
    void 标题为空时校验层拦截() throws Exception {
        mockMvc.perform(post("/api/articles")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"title": "", "content": "正文"}
                                """))
                .andExpect(jsonPath("$.code").value(ResultCode.BAD_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value("title 标题不能为空"));
    }

    @Test
    void 状态字段非法值被Pattern拦截() throws Exception {
        mockMvc.perform(post("/api/articles")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"title": "标题", "content": "正文", "status": "hacker"}
                                """))
                .andExpect(jsonPath("$.code").value(ResultCode.BAD_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value("status 状态只能是 draft 或 published"));
    }

    @Test
    void 文章详情返回视图对象() throws Exception {
        ArticleVO vo = new ArticleVO();
        vo.setId(7L);
        vo.setTitle("Redis 实战");
        vo.setLikes(3L);
        when(articleService.detail(7L)).thenReturn(vo);

        mockMvc.perform(get("/api/articles/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(7))
                .andExpect(jsonPath("$.data.likes").value(3));
    }

    @Test
    void 查不存在的文章得到统一404格式() throws Exception {
        when(articleService.detail(999L))
                .thenThrow(new BusinessException(ResultCode.NOT_FOUND, "文章不存在"));

        mockMvc.perform(get("/api/articles/999"))
                .andExpect(jsonPath("$.code").value(ResultCode.NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value("文章不存在"));
    }

    @Test
    void 列表接口的查询参数正确绑定分页对象() throws Exception {
        when(articleService.list(any())).thenReturn(
                PageResult.of(2, 1, 10, List.of(new com.example.blog.dto.response.ArticleListVO())));

        mockMvc.perform(get("/api/articles").param("page", "1").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.list.length()").value(1));
    }
}
