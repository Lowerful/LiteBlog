package com.example.blog.mapper;

import com.example.blog.dto.response.CommentVO;
import com.example.blog.entity.Comment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CommentMapper {

    /** 插入评论，回填自增主键 */
    void insert(Comment comment);

    /**
     * 按 id 查评论（连表带出所属文章的作者 id）。
     * 删除权限判定需要"评论人"和"文章作者"两个身份，一次 JOIN 全拿到
     */
    Comment findById(@Param("id") Long id);

    /** 某文章的评论列表（连用户表取昵称头像），按时间正序——配合 PageHelper 分页 */
    List<CommentVO> selectPageByArticleId(@Param("articleId") Long articleId);

    void deleteById(@Param("id") Long id);
}
