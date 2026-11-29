package com.example.blog;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 全链路集成测试：真实 HTTP 服务器 + 真实 MySQL 容器。
 *
 * 这是测试金字塔的塔尖——之前的单元测试 mock 掉依赖、切片测试 mock 掉 Service，
 * 只有这一层把【容器 → 拦截器 → 业务 → MyBatis → 真实数据库】整条链跑通。
 * 慢（起容器要几十秒），所以只放最关键的"主干流程不折断"用例。
 *
 * 注意 Redis 没有起容器：LikeService 的 redisCall 降级会兜底，
 * 顺便在真实环境验证了"Redis 挂掉系统仍可用"的容错设计。
 *
 * 本机没装 Docker 时跳过（@EnabledIf + disabledWithoutDocker 双保险），
 * 装好后此测试自动生效，无需改任何代码。
 */
@Testcontainers(disabledWithoutDocker = true)
@EnabledIf(value = "dockerAvailable", disabledReason = "本机无 Docker，跳过全链路集成测试")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FullStackIntegrationTest {

    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0.34")
            .withInitScript("sql/schema-test.sql");

    /** 把容器的连接信息注进 Spring 配置，覆盖 local 配置文件里的本机数据库 */
    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
    }

    /** JUnit 的条件方法：反射调用需 static，返回 false 则整个类跳过 */
    static boolean dockerAvailable() {
        try {
            DockerClientFactory.instance().client();
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    @Autowired
    private TestRestTemplate rest;

    @Test
    void 注册登录发文章全链路() {
        String unique = String.valueOf(System.currentTimeMillis());

        // 1. 注册
        var registerResp = rest.postForEntity("/api/auth/register",
                Map.of("username", "it" + unique, "password", "pass1234", "nickname", "集成测试"),
                Map.class);
        assertThat(registerResp.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(registerResp.getBody().get("code")).isEqualTo(0);

        // 2. 登录拿 token
        var loginResp = rest.postForEntity("/api/auth/login",
                Map.of("username", "it" + unique, "password", "pass1234"),
                Map.class);
        var loginData = (Map<?, ?>) loginResp.getBody().get("data");
        String token = (String) loginData.get("token");
        assertThat(token).isNotBlank();

        // 3. 带 token 创建文章
        var headers = new org.springframework.http.HttpHeaders();
        headers.setBearerAuth(token);
        var createResp = rest.postForEntity("/api/articles",
                new org.springframework.http.HttpEntity<>(
                        Map.of("title", "集成测试文章", "content", "Testcontainers 起的真实 MySQL", "status", "published"),
                        headers),
                Map.class);
        assertThat(createResp.getBody().get("code")).isEqualTo(0);
        Number articleId = (Number) createResp.getBody().get("data");
        assertThat(articleId.longValue()).isPositive();

        // 4. 匿名读取详情（公开接口），标题一致
        var detailResp = rest.getForEntity("/api/articles/" + articleId, Map.class);
        var detailData = (Map<?, ?>) detailResp.getBody().get("data");
        assertThat(detailData.get("title")).isEqualTo("集成测试文章");
        // Redis 未起容器，点赞数走降级路径从 DB 读到——不报错本身就是断言
        assertThat(((Number) detailData.get("likes")).longValue()).isZero();
    }
}
