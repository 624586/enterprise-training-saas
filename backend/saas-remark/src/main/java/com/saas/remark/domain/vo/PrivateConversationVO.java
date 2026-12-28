package com.saas.remark.domain.vo;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 私信会话摘要。
 */
@Data
@ApiModel("私信会话")
public class PrivateConversationVO {
    private Long peerUserId;
    private String lastContent;
    private LocalDateTime lastTime;
    private Long unreadCount;
}