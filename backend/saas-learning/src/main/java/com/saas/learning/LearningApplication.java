package com.saas.learning;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * 学习服务启动类。
 * <p>负责指派学习、学习记录、学习时长与企业积分。</p>
 *
 * @author saas
 */
@SpringBootApplication
@EnableFeignClients(basePackages = "com.saas.api.client") // 扫描 saas-api 中的 Feign 客户端
@MapperScan("com.saas.learning.mapper")                         // 扫描本服务的 MyBatis-Plus Mapper
public class LearningApplication {

    public static void main(String[] args) {
        SpringApplication.run(LearningApplication.class, args);
    }
}
