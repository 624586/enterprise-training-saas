package com.saas.remark.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.saas.api.client.MemberClient;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.common.exception.BizException;
import com.saas.common.utils.TenantContext;
import com.saas.common.utils.UserContext;
import com.saas.remark.domain.dto.PrivateMessageSendDTO;
import com.saas.remark.domain.po.PrivateMessage;
import com.saas.remark.domain.vo.PrivateConversationVO;
import com.saas.remark.domain.vo.PrivateMessageVO;
import com.saas.remark.mapper.PrivateMessageMapper;
import com.saas.remark.service.IPrivateMessageService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 私信业务实现。
 * <p>私信只能发给同一企业的员工。打开会话时，对方发来的未读消息会被自动标记为已读。</p>
 */
@Service
@RequiredArgsConstructor
public class PrivateMessageServiceImpl extends ServiceImpl<PrivateMessageMapper, PrivateMessage>
        implements IPrivateMessageService {

    /** 已读标记：0未读 1已读 */
    private static final int READ_FLAG_UNREAD = 0;
    private static final int READ_FLAG_READ = 1;

    private final MemberClient memberClient;

    @Override
    @Transactional
    public Long send(PrivateMessageSendDTO dto) {
        Long tenantId = requireTenant();
        Long userId = requireUser();
        if (Objects.equals(userId, dto.getToUserId())) {
            throw new BizException("不能给自己发送私信");
        }
        requireRecipientInTenant(tenantId, dto.getToUserId());

        PrivateMessage message = new PrivateMessage()
                .setTenantId(tenantId)
                .setFromUserId(userId)
                .setToUserId(dto.getToUserId())
                .setContent(dto.getContent().trim())
                .setReadFlag(READ_FLAG_UNREAD);
        save(message);
        return message.getId();
    }

    /** 接收人必须是当前企业的员工，防止跨企业发送私信。 */
    private void requireRecipientInTenant(Long tenantId, Long toUserId) {
        R<List<Long>> result = memberClient.employeeIds(tenantId, null);
        boolean inTenant = result != null && result.getCode() == 200
                && result.getData() != null && result.getData().contains(toUserId);
        if (!inTenant) {
            throw new BizException("接收人不属于当前企业");
        }
    }

    /**
     * 查询与某人的会话消息（按发送时间升序）。
     * 查询前会先把对方发来的未读消息标记为已读。
     */
    @Override
    @Transactional
    public PageDTO<PrivateMessageVO> conversation(Long peerUserId, PageQuery query) {
        Long tenantId = requireTenant();
        Long userId = requireUser();
        markRead(peerUserId);

        PageQuery condition = query == null ? new PageQuery() : query;
        Page<PrivateMessage> page = page(new Page<>(condition.getPageNo(), condition.getPageSize()),
                conversationWrapper(tenantId, userId, peerUserId));

        List<PrivateMessageVO> list = new ArrayList<>();
        for (PrivateMessage message : page.getRecords()) {
            PrivateMessageVO vo = new PrivateMessageVO();
            BeanUtils.copyProperties(message, vo);
            list.add(vo);
        }
        return new PageDTO<>(page.getTotal(), page.getPages(), list);
    }

    /** 双方之间的全部消息条件：A 发给 B 或 B 发给 A。 */
    private LambdaQueryWrapper<PrivateMessage> conversationWrapper(Long tenantId, Long userId, Long peerUserId) {
        return new LambdaQueryWrapper<PrivateMessage>()
                .eq(PrivateMessage::getTenantId, tenantId)
                .and(w -> w.and(x -> x.eq(PrivateMessage::getFromUserId, userId)
                                .eq(PrivateMessage::getToUserId, peerUserId))
                        .or(x -> x.eq(PrivateMessage::getFromUserId, peerUserId)
                                .eq(PrivateMessage::getToUserId, userId)))
                .orderByAsc(PrivateMessage::getCreateTime);
    }

    /**
     * 会话列表：每个对话方只保留最新一条消息作为摘要，并统计发给自己的未读数。
     * 结果按最新消息时间倒序（数据库查询已按时间倒序，首次出现即最新）。
     */
    @Override
    public List<PrivateConversationVO> conversations() {
        Long tenantId = requireTenant();
        Long userId = requireUser();
        List<PrivateMessage> messages = lambdaQuery()
                .eq(PrivateMessage::getTenantId, tenantId)
                .and(w -> w.eq(PrivateMessage::getFromUserId, userId)
                        .or().eq(PrivateMessage::getToUserId, userId))
                .orderByDesc(PrivateMessage::getCreateTime)
                .list();

        Map<Long, PrivateConversationVO> conversationByPeer = new LinkedHashMap<>();
        for (PrivateMessage message : messages) {
            Long peerId = peerOf(message, userId);
            PrivateConversationVO conversation = conversationByPeer.computeIfAbsent(
                    peerId, key -> newConversation(key, message));
            if (isUnreadForUser(message, userId)) {
                conversation.setUnreadCount(conversation.getUnreadCount() + 1);
            }
        }
        return new ArrayList<>(conversationByPeer.values());
    }

    /** 消息中对方的用户 ID。 */
    private Long peerOf(PrivateMessage message, Long userId) {
        return Objects.equals(message.getFromUserId(), userId) ? message.getToUserId() : message.getFromUserId();
    }

    private PrivateConversationVO newConversation(Long peerId, PrivateMessage latestMessage) {
        PrivateConversationVO vo = new PrivateConversationVO();
        vo.setPeerUserId(peerId);
        vo.setLastContent(latestMessage.getContent());
        vo.setLastTime(latestMessage.getCreateTime());
        vo.setUnreadCount(0L);
        return vo;
    }

    /** 发给当前用户且尚未读取的消息。 */
    private boolean isUnreadForUser(PrivateMessage message, Long userId) {
        return Objects.equals(message.getToUserId(), userId)
                && Objects.equals(message.getReadFlag(), READ_FLAG_UNREAD);
    }

    /** 当前用户的未读消息总数。 */
    @Override
    public Long unreadCount() {
        Long tenantId = requireTenant();
        Long userId = requireUser();
        return lambdaQuery()
                .eq(PrivateMessage::getTenantId, tenantId)
                .eq(PrivateMessage::getToUserId, userId)
                .eq(PrivateMessage::getReadFlag, READ_FLAG_UNREAD)
                .count();
    }

    /**
     * 把对方发给我的未读消息标记为已读。
     *
     * @return 本次标记的消息条数
     */
    @Override
    @Transactional
    public int markRead(Long peerUserId) {
        Long tenantId = requireTenant();
        Long userId = requireUser();
        long unreadCount = lambdaQuery()
                .eq(PrivateMessage::getTenantId, tenantId)
                .eq(PrivateMessage::getToUserId, userId)
                .eq(PrivateMessage::getFromUserId, peerUserId)
                .eq(PrivateMessage::getReadFlag, READ_FLAG_UNREAD)
                .count();
        if (unreadCount == 0) {
            return 0;
        }
        lambdaUpdate()
                .eq(PrivateMessage::getTenantId, tenantId)
                .eq(PrivateMessage::getToUserId, userId)
                .eq(PrivateMessage::getFromUserId, peerUserId)
                .eq(PrivateMessage::getReadFlag, READ_FLAG_UNREAD)
                .set(PrivateMessage::getReadFlag, READ_FLAG_READ)
                .update();
        return (int) unreadCount;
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
