package com.saas.pay.service.impl;

import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * XXL-Job 版支付 Outbox 扫描入口。
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "saas.job", name = "enabled", havingValue = "true")
public class PayOutboxXxlJobHandler {

    private final PayOutboxDispatcher dispatcher;

    @XxlJob("dispatchPayOutboxMessages")
    public void dispatchDueMessages() {
        int attempted = dispatcher.dispatchDueMessages();
        XxlJobHelper.log("支付 Outbox 本轮处理消息数: " + attempted);
    }
}
