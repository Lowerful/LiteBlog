package com.example.blog.service;

import com.example.blog.dto.response.TagVO;

import java.util.List;

public interface TagService {

    /**
     * 设置文章标签（整体替换语义）。
     * 多步写操作，方法上有 @Transactional：任何一步失败，已执行的删除/插入全部回滚。
     */
    void setArticleTags(Long articleId, List<String> tagNames);

    /** 全部标签及各自的文章数（标签云） */
    List<TagVO> listAll();
}
