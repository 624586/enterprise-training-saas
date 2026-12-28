package com.saas.message.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.saas.common.domain.dto.PageDTO;
import com.saas.message.domain.dto.MessageQueryDTO;
import com.saas.message.domain.dto.MessageSendDTO;
import com.saas.message.domain.dto.RemindDTO;
import com.saas.message.domain.po.Message;
import com.saas.message.domain.vo.MessageVO;
import com.saas.message.domain.vo.RemindResultVO;

import java.util.List;

/**
 * 站内信业务接口。
 */
public interface IMessageService extends IService<Message> {

    /** 分页查询当前用户消息 */
    PageDTO<MessageVO> pageMessages(MessageQueryDTO query);

    /** 当前用户未读消息数 */
    Long unreadCount();

    /** 查询消息详情 */
    MessageVO detail(Long id);

    /** 标记单条消息已读 */
    boolean markRead(Long id);

    /** 标记当前用户全部消息已读 */
    int markAllRead();

    /** 发送单条站内信 */
    Long send(MessageSendDTO dto);

    /** 批量生成站内信，供其他业务复用 */
    int sendBatch(Long tenantId, List<Long> userIds, Integer type, String title, String content);

    /** 发送学习或考试提醒 */
    RemindResultVO remind(RemindDTO dto);
}