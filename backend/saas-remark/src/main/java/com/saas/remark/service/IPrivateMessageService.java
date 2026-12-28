package com.saas.remark.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.remark.domain.dto.PrivateMessageSendDTO;
import com.saas.remark.domain.po.PrivateMessage;
import com.saas.remark.domain.vo.PrivateConversationVO;
import com.saas.remark.domain.vo.PrivateMessageVO;

import java.util.List;

/**
 * 私信业务接口。
 */
public interface IPrivateMessageService extends IService<PrivateMessage> {

    Long send(PrivateMessageSendDTO dto);

    PageDTO<PrivateMessageVO> conversation(Long peerUserId, PageQuery query);

    List<PrivateConversationVO> conversations();

    Long unreadCount();

    int markRead(Long peerUserId);
}