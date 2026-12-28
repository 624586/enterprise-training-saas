package com.saas.push.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 推送中心 RabbitMQ 拓扑。
 * <p>分发队列失败后进入重试队列，TTL 到期后自动回到分发队列。</p>
 */
@Configuration
public class PushMqConfig {

    public static final String DISPATCH_EXCHANGE = "saas.push.dispatch.exchange";
    public static final String DISPATCH_QUEUE = "saas.push.dispatch.queue";
    public static final String DISPATCH_ROUTING_KEY = "saas.push.dispatch";

    public static final String RETRY_EXCHANGE = "saas.push.retry.exchange";
    public static final String RETRY_QUEUE = "saas.push.retry.queue";
    public static final String RETRY_ROUTING_KEY = "saas.push.retry";

    /** 重试队列默认延迟，单位毫秒。 */
    public static final long RETRY_DELAY_MS = 30_000L;

    @Bean
    public MessageConverter rabbitMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public DirectExchange pushDispatchExchange() {
        return new DirectExchange(DISPATCH_EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange pushRetryExchange() {
        return new DirectExchange(RETRY_EXCHANGE, true, false);
    }

    @Bean
    public Queue pushDispatchQueue() {
        return QueueBuilder.durable(DISPATCH_QUEUE)
                .deadLetterExchange(RETRY_EXCHANGE)
                .deadLetterRoutingKey(RETRY_ROUTING_KEY)
                .build();
    }

    @Bean
    public Queue pushRetryQueue() {
        return QueueBuilder.durable(RETRY_QUEUE)
                .ttl((int) RETRY_DELAY_MS)
                .deadLetterExchange(DISPATCH_EXCHANGE)
                .deadLetterRoutingKey(DISPATCH_ROUTING_KEY)
                .build();
    }

    @Bean
    public Binding pushDispatchBinding() {
        return BindingBuilder.bind(pushDispatchQueue()).to(pushDispatchExchange()).with(DISPATCH_ROUTING_KEY);
    }

    @Bean
    public Binding pushRetryBinding() {
        return BindingBuilder.bind(pushRetryQueue()).to(pushRetryExchange()).with(RETRY_ROUTING_KEY);
    }
}
