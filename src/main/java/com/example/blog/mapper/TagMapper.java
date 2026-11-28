package com.example.blog.mapper;

import com.example.blog.dto.response.TagVO;
import com.example.blog.entity.Tag;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 标签与文章-标签关联的数据访问。
 *
 * 关联表（article_tag）的读写也收拢在这里——它没有独立的 Service，
 * 因为"关联"只是标签业务的一部分，单独为一张纯关系表建一套四层反而过度设计。
 */
@Mapper
public interface TagMapper {

    /** 按名称批量查标签（设置标签时回查 id 用） */
    List<Tag> selectByNames(@Param("names") List<String> names);

    /**
     * 批量插入标签，已存在的自动跳过（INSERT IGNORE 借 uk_name 唯一键实现幂等）。
     * 注意：被跳过的行不会回填自增 id，所以 id 一律通过 selectByNames 回查获得
     */
    void insertIgnoreBatch(@Param("names") List<String> names);

    /**
     * 查一批文章各自的标签（连表），每行一个 (articleId, name)。
     * 这是 N+1 问题的解法：列表页 10 篇文章，一次 IN 查询代替 10 次单独查询
     */
    List<Tag> selectByArticleIds(@Param("articleIds") List<Long> articleIds);

    /** 删除某文章的全部标签关联（整体替换语义的第一步） */
    void deleteByArticleId(@Param("articleId") Long articleId);

    /** 批量建立文章-标签关联 */
    void insertArticleTags(@Param("articleId") Long articleId, @Param("tagIds") List<Long> tagIds);

    /** 全部标签 + 各自被使用的文章数（GROUP BY 统计） */
    List<TagVO> selectAllWithCount();
}
