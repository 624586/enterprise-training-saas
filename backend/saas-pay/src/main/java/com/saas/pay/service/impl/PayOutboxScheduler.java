package com.saas.pay.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * XXL-Job 关闭时使用的本地单机 Outbox 轮询入口。
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "saas.job", name = "enabled", havingValue = "false", matchIfMissing = true)
public class PayOutboxScheduler {

    private final PayOutboxDispatcher dispatcher;

    @Scheduled(fixedDelayString = "${saas.pay.outbox.poll-interval-ms:5000}")
    public void dispatchDueMessages() {
        dispatcher.dispatchDueMessages();
    }
}
