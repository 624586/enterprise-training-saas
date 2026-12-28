package com.saas.tenant;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 租户服务启动类。
 * <p>负责企业租户、邀请码、套餐、订阅与账单。</p>
 *
 * @author saas
 */
@EnableScheduling
@SpringBootApplication
@EnableFeignClients(basePackages = "com.saas.api.client")
@MapperScan("com.saas.tenant.mapper")
public class TenantApplication {

    public static void main(String[] args) {
        SpringApplication.run(TenantApplication.class, args);
    }
}
