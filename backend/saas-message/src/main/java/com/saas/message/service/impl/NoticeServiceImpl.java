package com.saas.message.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.common.exception.BizException;
import com.saas.common.utils.TenantContext;
import com.saas.common.utils.UserContext;
import com.saas.message.domain.dto.NoticeFormDTO;
import com.saas.message.domain.po.Notice;
import com.saas.message.domain.vo.NoticeVO;
import com.saas.message.mapper.NoticeMapper;
import com.saas.message.service.IMessageService;
import com.saas.message.service.INoticeService;
import com.saas.message.service.RecipientResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 企业公告业务实现。
 * <p>发布公告时，先保存公告正文，再按目标范围给接收人各投递一条类型为“企业公告”的站内信。</p>
 */
@Service
@RequiredArgsConstructor
public class NoticeServiceImpl extends ServiceImpl<NoticeMapper, Notice> implements INoticeService {

    /** 公告目标类型：1全员、2指定员工 */
    private static final int TARGET_ALL = 1;
    private static final int TARGET_SPECIFIED = 2;

    /** 公告投递到站内信时使用的消息类型：4企业公告 */
    private static final int MESSAGE_TYPE_NOTICE = 4;

    /** 默认分页 */
    private static final int DEFAULT_PAGE_NO = 1;
    private static final int DEFAULT_PAGE_SIZE = 20;

    private final RecipientResolver recipientResolver;
    private final IMessageService messageService;

    @Override
    @Transactional
    public Long createNotice(NoticeFormDTO dto) {
        Long tenantId = requireTenant();
        Long userId = requireUser();
        int targetType = dto.getTargetType() == null ? TARGET_ALL : dto.getTargetType();
        if (targetType != TARGET_ALL && targetType != TARGET_SPECIFIED) {
            throw new BizException("公告目标类型仅支持 1全员、2指定员工");
        }

        // 指定员工对应消息模块的“名单”目标，全员对应“全员”目标
        int recipientTargetType = targetType == TARGET_SPECIFIED ? 3 : TARGET_ALL;
        List<Long> userIds = recipientResolver.resolve(tenantId, recipientTargetType, null, dto.getEmployeeIds());
        if (CollectionUtils.isEmpty(userIds)) {
            throw new BizException("没有可接收公告的员工");
        }

        Notice notice = new Notice()
                .setTenantId(tenantId)
                .setTitle(dto.getTitle().trim())
                .setContent(dto.getContent())
                .setTargetType(targetType)
                .setCreateBy(userId);
        save(notice);

        messageService.sendBatch(tenantId, userIds, MESSAGE_TYPE_NOTICE, notice.getTitle(), notice.getContent());
        return notice.getId();
    }

    @Override
    public PageDTO<NoticeVO> pageNotices(PageQuery query) {
        Long tenantId = requireTenant();
        PageQuery condition = query == null ? new PageQuery() : query;
        Page<Notice> page = lambdaQuery()
                .eq(Notice::getTenantId, tenantId)
                .orderByDesc(Notice::getCreateTime)
                .page(new Page<>(pageOf(condition.getPageNo()), sizeOf(condition.getPageSize())));

        List<NoticeVO> list = new ArrayList<>();
        for (Notice notice : page.getRecords()) {
            list.add(toVO(notice));
        }
        return new PageDTO<>(page.getTotal(), page.getPages(), list);
    }

    private int pageOf(Integer pageNo) {
        return pageNo == null || pageNo < 1 ? DEFAULT_PAGE_NO : pageNo;
    }

    private int sizeOf(Integer pageSize) {
        return pageSize == null || pageSize < 1 ? DEFAULT_PAGE_SIZE : pageSize;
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

    private NoticeVO toVO(Notice notice) {
        NoticeVO vo = new NoticeVO();
        BeanUtils.copyProperties(notice, vo);
        return vo;
    }
}
