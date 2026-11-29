package com.example.blog.controller;

import com.example.blog.common.ResultCode;
import com.example.blog.dto.request.RegisterRequest;
import com.example.blog.dto.response.UserVO;
import com.example.blog.exception.BusinessException;
import com.example.blog.interceptor.LoginInterceptor;
import com.example.blog.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 认证接口的 Web 层切片测试。
 *
 * @WebMvcTest 只装配 Web 层：Controller + 全局异常处理器 + 拦截器注册，
 * Service 用 @MockitoBean 替身——这是"测试金字塔"中间层的标准姿势：
 * 比单元测试覆盖面宽（走真实的 JSON 反序列化、参数校验、异常翻译），
 * 比全容器测试快得多（不起数据库、不起 Redis）。
 *
 * WebMvcConfig（WebMvcConfigurer）会被切片自动带进来，它依赖 LoginInterceptor，
 * 所以这里也 mock 掉拦截器并放行——认证是拦截器的职责，不属于本层测试范围。
 */
@WebMvcTest(AuthController.class)
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private LoginInterceptor loginInterceptor;

    @BeforeEach
    void passInterceptor() {
        lenient().when(loginInterceptor.preHandle(any(HttpServletRequest.class),
                        any(HttpServletResponse.class), any()))
                .thenReturn(true);
    }

    @Test
    void 注册成功返回用户信息() throws Exception {
        when(authService.register(any(RegisterRequest.class)))
                .thenReturn(UserVO.builder().id(1L).username("alice").nickname("alice").build());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"username": "alice", "password": "pass1234"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.username").value("alice"))
                .andExpect(jsonPath("$.data.password").doesNotExist());
    }

    @Test
    void 用户名格式非法时校验层拦截() throws Exception {
        // 用户名带连字符，不满足 ^[a-zA-Z0-9_]{4,20}$——请求根本到不了 Service
        mockMvc.perform(post("/api/auth/register")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"username": "bad-name!", "password": "pass1234"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(ResultCode.BAD_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value("username 用户名只能是 4-20 位字母、数字或下划线"));
    }

    @Test
    void 密码过短时校验层拦截() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"username": "alice", "password": "123"}
                                """))
                .andExpect(jsonPath("$.code").value(ResultCode.BAD_REQUEST.getCode()));
    }

    @Test
    void 用户名重复时业务异常被统一翻译() throws Exception {
        when(authService.register(any(RegisterRequest.class)))
                .thenThrow(new BusinessException(ResultCode.CONFLICT, "用户名已被占用"));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"username": "alice", "password": "pass1234"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(ResultCode.CONFLICT.getCode()))
                .andExpect(jsonPath("$.message").value("用户名已被占用"));
    }

    @Test
    void 请求体不是JSON时返回参数错误() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(APPLICATION_JSON)
                        .content("not-json"))
                .andExpect(jsonPath("$.code").value(ResultCode.BAD_REQUEST.getCode()));
    }
}
