package com.saas.message.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.exception.BizException;
import com.saas.common.utils.TenantContext;
import com.saas.common.utils.UserContext;
import com.saas.message.domain.dto.MessageQueryDTO;
import com.saas.message.domain.dto.MessageSendDTO;
import com.saas.message.domain.dto.RemindDTO;
import com.saas.message.domain.po.Message;
import com.saas.message.domain.vo.MessageVO;
import com.saas.message.domain.vo.RemindResultVO;
import com.saas.message.mapper.MessageMapper;
import com.saas.message.service.IMessageService;
import com.saas.message.service.RecipientResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;

/**
 * 站内信业务实现。
 * <p>消息类型：1系统通知、2学习提醒、3考试提醒、4企业公告。读状态：0未读 1已读。
 * 所有查询与修改都限定“当前企业 + 当前用户”，用户只能看到和操作自己的消息。</p>
 */
@Service
@RequiredArgsConstructor
public class MessageServiceImpl extends ServiceImpl<MessageMapper, Message> implements IMessageService {

    /** 读状态 */
    private static final int READ_FLAG_UNREAD = 0;
    private static final int READ_FLAG_READ = 1;

    /** 消息类型 */
    private static final int TYPE_SYSTEM = 1;
    private static final int TYPE_STUDY_REMIND = 2;
    private static final int TYPE_EXAM_REMIND = 3;
    private static final int TYPE_NOTICE = 4;

    /** 分页默认值 */
    private static final int DEFAULT_PAGE_NO = 1;
    private static final int DEFAULT_PAGE_SIZE = 20;

    /** 批量写入的分批大小 */
    private static final int BATCH_SIZE = 500;

    private final RecipientResolver recipientResolver;

    // ==================== 查询 ====================

    /** 分页查询我的消息，支持按类型、读状态与关键字（标题或内容）筛选，按时间倒序。 */
    @Override
    public PageDTO<MessageVO> pageMessages(MessageQueryDTO query) {
        Long tenantId = requireTenant();
        Long userId = requireUser();
        MessageQueryDTO condition = query == null ? new MessageQueryDTO() : query;

        LambdaQueryWrapper<Message> wrapper = new LambdaQueryWrapper<Message>()
                .eq(Message::getTenantId, tenantId)
                .eq(Message::getUserId, userId)
                .eq(condition.getType() != null, Message::getType, condition.getType())
                .eq(condition.getReadFlag() != null, Message::getReadFlag, condition.getReadFlag());
        if (StringUtils.hasText(condition.getKeyword())) {
            String keyword = condition.getKeyword().trim();
            wrapper.and(w -> w.like(Message::getTitle, keyword).or().like(Message::getContent, keyword));
        }
        wrapper.orderByDesc(Message::getCreateTime).orderByDesc(Message::getId);

        Page<Message> page = page(new Page<>(pageOf(condition.getPageNo()), sizeOf(condition.getPageSize())), wrapper);
        List<MessageVO> list = new ArrayList<>();
        for (Message message : page.getRecords()) {
            list.add(toVO(message));
        }
        return new PageDTO<>(page.getTotal(), page.getPages(), list);
    }

    private int pageOf(Integer pageNo) {
        return pageNo == null || pageNo < 1 ? DEFAULT_PAGE_NO : pageNo;
    }

    private int sizeOf(Integer pageSize) {
        return pageSize == null || pageSize < 1 ? DEFAULT_PAGE_SIZE : pageSize;
    }

    @Override
    public Long unreadCount() {
        Long tenantId = requireTenant();
        Long userId = requireUser();
        return lambdaQuery()
                .eq(Message::getTenantId, tenantId)
                .eq(Message::getUserId, userId)
                .eq(Message::getReadFlag, READ_FLAG_UNREAD)
                .count();
    }

    @Override
    public MessageVO detail(Long id) {
        return toVO(requireOwnMessage(id));
    }

    // ==================== 已读 ====================

    /** 标记单条消息已读。已读时直接返回成功，保证重复调用安全。 */
    @Override
    @Transactional
    public boolean markRead(Long id) {
        Message message = requireOwnMessage(id);
        if (Objects.equals(message.getReadFlag(), READ_FLAG_READ)) {
            return true;
        }
        message.setReadFlag(READ_FLAG_READ);
        return updateById(message);
    }

    /**
     * 全部标记已读。先统计未读数，没有未读时直接返回 0，否则执行条件更新。
     *
     * @return 本次标记的条数
     */
    @Override
    @Transactional
    public int markAllRead() {
        Long tenantId = requireTenant();
        Long userId = requireUser();
        long unreadCount = lambdaQuery()
                .eq(Message::getTenantId, tenantId)
                .eq(Message::getUserId, userId)
                .eq(Message::getReadFlag, READ_FLAG_UNREAD)
                .count();
        if (unreadCount == 0) {
            return 0;
        }
        lambdaUpdate()
                .eq(Message::getTenantId, tenantId)
                .eq(Message::getUserId, userId)
                .eq(Message::getReadFlag, READ_FLAG_UNREAD)
                .set(Message::getReadFlag, READ_FLAG_READ)
                .update();
        return (int) unreadCount;
    }

    // ==================== 发送与提醒 ====================

    /** 手工发送站内信给一名员工，接收人必须属于当前企业。 */
    @Override
    @Transactional
    public Long send(MessageSendDTO dto) {
        Long tenantId = requireTenant();
        requireUser();
        recipientResolver.ensureEmployee(tenantId, dto.getUserId());

        Message message = buildMessage(tenantId, dto.getUserId(), dto.getType(), dto.getTitle(), dto.getContent());
        save(message);
        return message.getId();
    }

    /** 按给定接收人批量写入站内信，供公告等业务复用。调用方必须已校验企业上下文。 */
    @Override
    @Transactional
    public int sendBatch(Long tenantId, List<Long> userIds, Integer type, String title, String content) {
        if (tenantId == null || tenantId == 0) {
            throw new BizException("缺少企业上下文");
        }
        return saveMessages(tenantId, userIds, type, title, content);
    }

    /**
     * 学习或考试提醒：按接收范围解析员工，写入提醒消息。
     * 标题和内容为空时使用默认文案。
     */
    @Override
    @Transactional
    public RemindResultVO remind(RemindDTO dto) {
        Long tenantId = requireTenant();
        requireUser();
        if (!isReminderType(dto.getType())) {
            throw new BizException("提醒类型仅支持 2学习提醒、3考试提醒");
        }

        List<Long> userIds = recipientResolver.resolve(tenantId, dto.getTargetType(),
                dto.getDepartmentId(), dto.getEmployeeIds());
        if (CollectionUtils.isEmpty(userIds)) {
            throw new BizException("没有可提醒的员工");
        }

        boolean studyRemind = Objects.equals(dto.getType(), TYPE_STUDY_REMIND);
        // 未填写标题或内容时使用按提醒类型的默认文案
        String title = dto.getTitle();
        if (StringUtils.hasText(title)) {
            title = title.trim();
        } else {
            title = studyRemind ? "学习提醒" : "考试提醒";
        }
        String content = dto.getContent();
        if (StringUtils.hasText(content)) {
            content = content.trim();
        } else {
            content = studyRemind ? "您有未完成的学习任务，请及时完成。" : "您有未完成的考试，请及时参加。";
        }

        int total = saveMessages(tenantId, userIds, dto.getType(), title, content);
        return new RemindResultVO(dto.getType(), total);
    }

    private boolean isReminderType(Integer type) {
        return Objects.equals(type, TYPE_STUDY_REMIND) || Objects.equals(type, TYPE_EXAM_REMIND);
    }

    /**
     * 批量写入消息：接收人去除空值与重复后，按 BATCH_SIZE 分批保存。
     * 写入需要企业上下文，因此临时切换到目标企业，结束后还原调用方的租户。
     */
    private int saveMessages(Long tenantId, List<Long> userIds, Integer type, String title, String content) {
        if (CollectionUtils.isEmpty(userIds)) {
            return 0;
        }
        Long previousTenant = TenantContext.getTenant();
        boolean switched = !Objects.equals(previousTenant, tenantId);
        if (switched) {
            TenantContext.setTenant(tenantId);
        }
        try {
            List<Message> messages = buildMessages(tenantId, userIds, type, title, content);
            if (messages.isEmpty()) {
                return 0;
            }
            saveBatch(messages, BATCH_SIZE);
            return messages.size();
        } finally {
            if (switched) {
                restoreTenant(previousTenant);
            }
        }
    }

    /** 为每个去重后的接收人构造一条消息。 */
    private List<Message> buildMessages(Long tenantId, List<Long> userIds, Integer type, String title, String content) {
        // LinkedHashSet 去重并保持顺序，避免 contains 在大名单下的 O(n²) 开销
        LinkedHashSet<Long> uniqueUserIds = new LinkedHashSet<>();
        for (Long userId : userIds) {
            if (userId != null) {
                uniqueUserIds.add(userId);
            }
        }
        List<Message> messages = new ArrayList<>();
        for (Long userId : uniqueUserIds) {
            messages.add(buildMessage(tenantId, userId, type, title, content));
        }
        return messages;
    }

    private Message buildMessage(Long tenantId, Long userId, Integer type, String title, String content) {
        return new Message()
                .setTenantId(tenantId)
                .setUserId(userId)
                .setType(type == null ? TYPE_SYSTEM : type)
                .setReadFlag(READ_FLAG_UNREAD)
                .setTitle(title)
                .setContent(content);
    }

    // ==================== 工具方法 ====================

    /**
     * 查询属于当前用户的消息。消息不存在或不属于当前用户时统一返回“消息不存在”，
     * 不向调用方暴露消息是否存在。
     */
    private Message requireOwnMessage(Long id) {
        Long tenantId = requireTenant();
        Long userId = requireUser();
        if (id == null) {
            throw new BizException("消息不存在");
        }
        Message message = lambdaQuery()
                .eq(Message::getTenantId, tenantId)
                .eq(Message::getId, id)
                .eq(Message::getUserId, userId)
                .one();
        if (message == null) {
            throw new BizException("消息不存在");
        }
        return message;
    }

    private void restoreTenant(Long previousTenant) {
        if (previousTenant == null) {
            TenantContext.removeTenant();
        } else {
            TenantContext.setTenant(previousTenant);
        }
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

    private MessageVO toVO(Message message) {
        MessageVO vo = new MessageVO();
        BeanUtils.copyProperties(message, vo);
        return vo;
    }
}
