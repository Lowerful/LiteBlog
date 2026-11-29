package com.example.blog.config;

import com.example.blog.interceptor.LoginInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Paths;

/**
 * Web 配置：注册拦截器并圈定它的作用范围。
 *
 * 策略是"默认拦截 /api/**，白名单放行"——新增接口默认受保护，
 * 想公开必须显式加白名单，安全上犯错的代价更小。
 */
@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    private final LoginInterceptor loginInterceptor;

    /** 与 FileStorageService 共用同一份配置，存储和访问指向同一个目录 */
    @Value("${blog.upload.dir:./uploads}")
    private String uploadDir;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(loginInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns(
                        "/api/auth/register",
                        "/api/auth/login",
                        "/api/health"
                );
    }

    /**
     * CORS 跨域配置：允许前端开发服务器（Vite，端口 5173）访问 API。
     *
     * 为什么需要：浏览器的同源策略要求"协议+域名+端口"三者全同才算同源，
     * 5173 → 8080 端口不同，跨域请求会被浏览器拦截（注意：拦截发生在浏览器侧，
     * 响应缺少 CORS 头时浏览器拒绝把结果交给页面代码）。
     *
     * @Component 前后端分离的两种解法：
     * 1. 后端配 CORS（本方法）——生产/开发通吃，权限控制权在后端
     * 2. 前端 dev proxy（vite.config.js）——把 /api 转发给 8080，请求同源自然没跨域
     *    但只解决开发期；两者都在项目里，形成对照
     *
     * /uploads/** 不需要配：图片是 <img src> 标签加载，不受同源策略限制
     * （同源策略只限制 JS 读取响应，不限制展示媒体资源）
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins("http://localhost:5173")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .maxAge(3600);
    }

    /**
     * 静态资源映射：把 /uploads/** 映射到本地磁盘目录。
     *
     * 为什么不直接把文件放进 src/main/resources/static？三个理由：
     * 1. static 目录打进 jar 包，运行期往里写文件做不到（jar 是只读的）
     * 2. 重新打包会覆盖上传内容，用户数据全丢
     * 3. 独立目录 + 显式映射 = 存储位置可配置，将来换 OSS/S3 只改这一处
     *
     * /uploads 不在 /api/** 之下，天然绕过登录拦截器——图片要公开展示，
     * 本来就不该要求登录；这也印证了"白名单之外默认受保护"策略的省心之处
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // file: URL 需要绝对路径且以 / 结尾，否则目录匹配不生效
        String location = Paths.get(uploadDir).toAbsolutePath().normalize().toUri().toString();
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations(location);
    }
}
