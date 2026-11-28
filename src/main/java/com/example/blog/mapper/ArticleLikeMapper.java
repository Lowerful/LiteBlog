package com.example.blog.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 点赞表（article_like）的数据访问。没有对应实体类——
 * 这张表的每一行都是"(article_id, user_id)"关系事实本身，
 * 联合主键即全部业务字段，用不到承载实体的 POJO。
 */
@Mapper
public interface ArticleLikeMapper {

    /**
     * 插入点赞记录，返回受影响行数。
     * INSERT IGNORE 借联合主键 (article_id, user_id) 幂等：重复点赞返回 0 而不是抛异常，
     * 由 Service 根据行数判断——并发下两人同时点赞同文章，数据库天然挡住第二次
     */
    int insert(@Param("articleId") Long articleId, @Param("userId") Long userId);

    /** 取消点赞，返回受影响行数（0 = 本来就没点过） */
    int delete(@Param("articleId") Long articleId, @Param("userId") Long userId);

    /** 某文章的全部点赞人 id——Redis 未命中时回源重建缓存用 */
    List<Long> selectUserIdsByArticleId(@Param("articleId") Long articleId);
}
