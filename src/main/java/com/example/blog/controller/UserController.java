package com.example.blog.controller;

import com.example.blog.common.Result;
import com.example.blog.dto.response.UserVO;
import com.example.blog.service.UserService;
import com.example.blog.util.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 用户接口。/users/me 在拦截器保护范围内，走到这里说明一定已登录，
 * 所以直接从 UserContext 取身份即可。
 */
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/me")
    public Result<UserVO> me() {
        return Result.ok(userService.getUserById(UserContext.requireUserId()));
    }

    /**
     * 头像上传。multipart/form-data 里的二进制文件由容器解析成 MultipartFile——
     * Controller 拿到的已经是"一个文件对象"，和拿一个字符串参数没有体验差别，
     * 这就是 Spring MVC 对文件上传的封装。
     * consumes 声明只接受 multipart 请求，用别的 Content-Type 会得到 415
     */
    @PostMapping(value = "/me/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<String> uploadAvatar(@RequestParam("file") MultipartFile file) {
        return Result.ok(userService.updateAvatar(UserContext.requireUserId(), file));
    }
}
