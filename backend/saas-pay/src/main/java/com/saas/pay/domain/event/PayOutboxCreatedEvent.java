package com.saas.pay.domain.event;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 本地事务提交后立即投递指定 Outbox 消息。
 */
@Getter
@AllArgsConstructor
public class PayOutboxCreatedEvent {

    private final Long messageId;
}
