package com.example.blog.service;

import com.example.blog.dto.response.UserVO;
import org.springframework.web.multipart.MultipartFile;

public interface UserService {

    /** 按 id 查询用户公开信息（不含密码） */
    UserVO getUserById(Long userId);

    /** 上传并更新头像，返回可访问的 URL */
    String updateAvatar(Long userId, MultipartFile file);
}
