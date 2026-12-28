package com.saas.push;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * 推送中心启动类。
 * <p>负责向大规模员工推送培训任务与通知。</p>
 *
 * @author saas
 */
@EnableRabbit
@SpringBootApplication
@EnableFeignClients(basePackages = "com.saas.api.client")
@MapperScan("com.saas.push.mapper")
public class PushApplication {

    public static void main(String[] args) {
        SpringApplication.run(PushApplication.class, args);
    }
}
