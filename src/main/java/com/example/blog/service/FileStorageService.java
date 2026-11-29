package com.example.blog.service;

import com.example.blog.common.ResultCode;
import com.example.blog.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * 文件存储组件：把上传的文件安全地落到本地磁盘。
 *
 * 为什么没有接口？之前 Service 都是"接口 + 实现"——那是给"有多个业务语义、
 * 可能换实现"的能力准备的。文件存储是纯技术设施，行为只有一种（存盘返回 URL），
 * 直接一个具体类即可。模式服务于需求，而不是仪式。
 *
 * 三条安全红线（文件上传是 Web 安全的高危区）：
 *
 * 1.【不用用户上传的原始文件名做服务端文件名】原始文件名完全不可信：
 *    - 路径穿越："../../evil.jsp" 想把文件写到上传目录之外
 *    - 同名覆盖："logo.png" 想覆盖系统已有文件
 *    - 特殊字符：中文、空格、\r\n 等，轻则 URL 异常重则注入
 *    服务端文件名一律 UUID 生成，原始文件名只用一次就丢——提取扩展名。
 *
 * 2.【扩展名白名单】看住"能进来的文件类型"。注意校验的是文件名的扩展名
 *    而不是请求头 Content-Type——后者由客户端随意填写，毫不可信。
 *    .jsp/.html/.exe 等可执行内容从源头挡在门外。
 *
 * 3.【大小限制】在 application.yaml 的 spring.servlet.multipart 里配置，
 *    超限在进入业务代码之前就被容器拒绝——防大文件撑爆内存和磁盘。
 */
@Slf4j
@Component
public class FileStorageService {

    /** 允许的图片扩展名（全小写，校验时先 toLowerCase） */
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "gif", "webp");

    /** 上传目录的绝对路径（构造时把配置的相对路径钉死成绝对路径，避免受工作目录变化影响） */
    private final Path rootDir;

    public FileStorageService(@Value("${blog.upload.dir:./uploads}") String uploadDir) {
        this.rootDir = Paths.get(uploadDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(rootDir);
        } catch (IOException e) {
            throw new IllegalStateException("无法创建上传目录: " + rootDir, e);
        }
    }

    /**
     * 存储文件，返回可直接访问的 URL 路径，如 /uploads/avatar/3f2a...c9.png。
     *
     * @param file     上传的文件
     * @param category 业务分类，用作子目录（avatar）。多业务共用存储时互不干扰
     */
    public String store(MultipartFile file, String category) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "请选择要上传的文件");
        }

        // 提取扩展名：取原始文件名最后一个点之后的部分，统一小写
        String original = file.getOriginalFilename();
        String ext = resolveExtension(original);
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "不支持的文件类型，仅允许图片（jpg/png/gif/webp）");
        }

        // 分类子目录也做一次净化：只允许字母数字，防止 category 参数被塞进 ../
        String safeCategory = category.replaceAll("[^a-zA-Z0-9_-]", "");
        Path targetDir = rootDir.resolve(safeCategory).normalize();
        // 防御性确认：normalize 后必须仍在根目录之内（纵深防御，宁可多查一次）
        if (!targetDir.startsWith(rootDir)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "非法的存储路径");
        }

        String storedName = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        Path target = targetDir.resolve(storedName);
        try {
            Files.createDirectories(targetDir);
            try (var in = file.getInputStream()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            log.error("文件存储失败", e);
            throw new BusinessException(ResultCode.INTERNAL_ERROR, "文件保存失败，请稍后重试");
        }
        log.info("file stored: {} ({} bytes, original={})", target, file.getSize(), original);
        return "/uploads/" + safeCategory + "/" + storedName;
    }

    /** 提取扩展名；没有点、点在末尾、或扩展名带非法字符，一律返回不可能通过白名单的空串 */
    private String resolveExtension(String original) {
        if (original == null) {
            return "";
        }
        int dot = original.lastIndexOf('.');
        if (dot < 0 || dot == original.length() - 1) {
            return "";
        }
        return original.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
