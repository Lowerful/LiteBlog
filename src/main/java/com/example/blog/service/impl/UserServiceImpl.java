package com.example.blog.service.impl;

import com.example.blog.common.ResultCode;
import com.example.blog.dto.response.UserVO;
import com.example.blog.entity.User;
import com.example.blog.exception.BusinessException;
import com.example.blog.mapper.UserMapper;
import com.example.blog.service.FileStorageService;
import com.example.blog.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserMapper userMapper;
    private final FileStorageService fileStorage;

    @Override
    public UserVO getUserById(Long userId) {
        User user = userMapper.findById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "用户不存在");
        }
        return UserVO.from(user);
    }

    @Override
    public String updateAvatar(Long userId, MultipartFile file) {
        // 文件校验与落盘交给存储组件（单一职责），这里只关心"这个人"和"这个 URL"
        String url = fileStorage.store(file, "avatar");
        userMapper.updateAvatar(userId, url);
        return url;
    }
}
