package com.saas.remark.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.common.exception.BizException;
import com.saas.common.utils.TenantContext;
import com.saas.common.utils.UserContext;
import com.saas.remark.domain.dto.CommentFormDTO;
import com.saas.remark.domain.po.Comment;
import com.saas.remark.domain.vo.CommentVO;
import com.saas.remark.mapper.CommentMapper;
import com.saas.remark.service.ICommentService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 评论业务实现。
 * <p>评论挂在某个业务对象（bizType + bizId，如课程、小节）下。回复时父评论必须属于同一业务对象；
 * 只能删除自己发表的评论。</p>
 */
@Service
@RequiredArgsConstructor
public class CommentServiceImpl extends ServiceImpl<CommentMapper, Comment> implements ICommentService {

    /** 顶层评论的父 ID */
    private static final long ROOT_PARENT_ID = 0L;

    @Override
    @Transactional
    public Long createComment(CommentFormDTO dto) {
        Long tenantId = requireTenant();
        Long userId = requireUser();
        Long parentId = dto.getParentId() == null ? ROOT_PARENT_ID : dto.getParentId();
        if (parentId > ROOT_PARENT_ID) {
            requireParentComment(parentId, dto);
        }

        Comment comment = new Comment()
                .setTenantId(tenantId)
                .setBizType(dto.getBizType().trim())
                .setBizId(dto.getBizId())
                .setUserId(userId)
                .setParentId(parentId)
                .setContent(dto.getContent().trim());
        save(comment);
        return comment.getId();
    }

    /** 回复的父评论必须存在，且与当前评论属于同一业务对象。 */
    private void requireParentComment(Long parentId, CommentFormDTO dto) {
        Comment parent = getById(parentId);
        boolean sameTarget = parent != null
                && Objects.equals(parent.getBizType(), dto.getBizType())
                && Objects.equals(parent.getBizId(), dto.getBizId());
        if (!sameTarget) {
            throw new BizException("回复的评论不存在");
        }
    }

    /** 按发表时间升序分页查询某业务对象下的评论（含回复）。 */
    @Override
    public PageDTO<CommentVO> pageComments(String bizType, Long bizId, PageQuery query) {
        PageQuery condition = query == null ? new PageQuery() : query;
        Page<Comment> page = lambdaQuery()
                .eq(Comment::getBizType, bizType)
                .eq(Comment::getBizId, bizId)
                .orderByAsc(Comment::getCreateTime)
                .page(new Page<>(condition.getPageNo(), condition.getPageSize()));

        List<CommentVO> list = new ArrayList<>();
        for (Comment comment : page.getRecords()) {
            CommentVO vo = new CommentVO();
            BeanUtils.copyProperties(comment, vo);
            list.add(vo);
        }
        return new PageDTO<>(page.getTotal(), page.getPages(), list);
    }

    @Override
    @Transactional
    public boolean deleteComment(Long id) {
        Long userId = requireUser();
        Comment comment = getById(id);
        if (comment == null) {
            throw new BizException("评论不存在");
        }
        if (!Objects.equals(comment.getUserId(), userId)) {
            throw new BizException("只能删除自己的评论");
        }
        return removeById(id);
    }

    private Long requireTenant() {
        Long tenantId = TenantContext.getTenant();
        if (tenantId == null || tenantId == 0) {
            throw new BizException("缺少企业上下文");
        }
        return tenantId;
    }

    private Long requireUser() {
        Long userId = UserContext.getUser();
        if (userId == null) {
            throw new BizException(401, "请先登录");
        }
        return userId;
    }
}
