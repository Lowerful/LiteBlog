package com.example.blog.service;

public interface LikeService {

    /** 点赞。DB 插入成功后同步写 Redis 缓存 */
    void like(Long articleId);

    /** 取消点赞。DB 删除成功后同步删 Redis 成员 */
    void unlike(Long articleId);

    /** 点赞数。优先读 Redis（SCARD），key 不存在时回源 DB 重建 */
    long likesCount(Long articleId);

    /** 某用户是否点过赞。游客（userId 为 null）恒为 false */
    boolean likedByMe(Long articleId, Long userId);
}
