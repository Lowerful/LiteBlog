package com.example.blog.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * 评论条目。评论人信息只需昵称和头像——邮箱、密码等敏感字段永远不出现在 VO 里。
 */
@Getter
@Builder
public class CommentVO {

    private final Long id;
    private final String content;
    private final Long userId;
    private final String userNickname;
    private final String userAvatar;
    private final LocalDateTime createdAt;
}
