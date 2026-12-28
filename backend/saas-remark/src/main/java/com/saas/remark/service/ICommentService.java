package com.saas.remark.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.remark.domain.dto.CommentFormDTO;
import com.saas.remark.domain.po.Comment;
import com.saas.remark.domain.vo.CommentVO;

/**
 * 评论业务接口。
 */
public interface ICommentService extends IService<Comment> {

    Long createComment(CommentFormDTO dto);

    PageDTO<CommentVO> pageComments(String bizType, Long bizId, PageQuery query);

    boolean deleteComment(Long id);
}