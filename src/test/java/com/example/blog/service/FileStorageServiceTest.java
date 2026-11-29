package com.example.blog.service;

import com.example.blog.exception.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * FileStorageService 单元测试：聚焦文件上传的三条安全红线。
 * 用 @TempDir 造临时上传目录，测试结束自动清理，不污染项目目录。
 */
class FileStorageServiceTest {

    @TempDir
    Path tempDir;

    private FileStorageService storage;

    @BeforeEach
    void setUp() {
        storage = new FileStorageService(tempDir.toString());
    }

    private MockMultipartFile file(String name, byte[] content) {
        return new MockMultipartFile("file", name, "image/png", content);
    }

    @Test
    void 空文件被拒绝() {
        MockMultipartFile empty = new MockMultipartFile("file", new byte[0]);
        assertThatThrownBy(() -> storage.store(empty, "avatar"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("请选择");
    }

    @Test
    void 非白名单扩展名被拒绝() {
        assertThatThrownBy(() -> storage.store(file("shell.jsp", new byte[]{1}), "avatar"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("不支持的文件类型");
        assertThatThrownBy(() -> storage.store(file("virus.exe", new byte[]{1}), "avatar"))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> storage.store(file("noext", new byte[]{1}), "avatar"))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void 大写扩展名归一化后放行() {
        String url = storage.store(file("photo.JPG", new byte[]{1, 2, 3}), "avatar");
        assertThat(url).endsWith(".jpg");
    }

    @Test
    void 原始文件名不参与服务端文件名_路径穿越被消除() throws IOException {
        // 恶意文件名试图穿越目录——UUID 文件名方案下它不可能影响落盘位置
        String url = storage.store(file("../../evil.png", new byte[]{1}), "avatar");
        assertThat(url).startsWith("/uploads/avatar/").endsWith(".png");

        // 落盘文件确实在 avatar 子目录内，且文件名与恶意文件名毫无关系
        Path avatarDir = tempDir.resolve("avatar");
        try (var list = Files.list(avatarDir)) {
            assertThat(list.count()).isEqualTo(1);
        }
    }

    @Test
    void 非法分类参数被净化() {
        // category 里塞了 ../ 也不允许跑出根目录
        String url = storage.store(file("a.png", new byte[]{1}), "av../atar/../x");
        assertThat(url).startsWith("/uploads/");
        // 只剩字母数字和下划线连字符
        String category = url.split("/")[2];
        assertThat(category).matches("[a-zA-Z0-9_-]+");
    }

    @Test
    void 成功上传返回可访问URL且文件真实存在() throws IOException {
        byte[] content = {(byte) 0x89, 'P', 'N', 'G'};
        String url = storage.store(file("head.png", content), "avatar");

        assertThat(url).startsWith("/uploads/avatar/");

        String storedName = Path.of(url).getFileName().toString();
        Path stored = tempDir.resolve("avatar").resolve(storedName);
        assertThat(stored).exists();
        assertThat(Files.readAllBytes(stored)).isEqualTo(content);
    }
}
