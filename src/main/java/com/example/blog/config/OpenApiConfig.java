package com.example.blog.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI 文档全局配置。
 *
 * Controller 上的注解负责"每个接口长什么样"，这里负责"整份文档的骨架"：
 * 标题、版本描述，以及最重要的——声明 JWT Bearer 安全方案。
 * 声明之后 Swagger UI 右上角会出现 Authorize 按钮，把登录拿到的 token 粘进去，
 * 后续请求自动带上 Authorization 头，可以直接在页面里调试受保护接口。
 *
 * addSecurityItem 是全局应用：所有接口默认挂上这把锁的标记。
 * 注册/登录本身不需要 token，但"文档上多画一个锁"无害，比逐个接口配置省事。
 */
@Configuration
public class OpenApiConfig {

    private static final String SECURITY_SCHEME_NAME = "bearer-jwt";

    @Bean
    public OpenAPI liteBlogOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("LiteBlog API")
                        .description("个人博客系统——教学项目。先通过 /api/auth/register 注册、"
                                + "/api/auth/login 登录拿 token，点右上角 Authorize 粘贴后即可调试全部接口。")
                        .version("v1"))
                .components(new Components().addSecuritySchemes(SECURITY_SCHEME_NAME,
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME_NAME));
    }
}
