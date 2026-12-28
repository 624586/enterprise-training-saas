package com.saas.exam;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * 测评服务启动类。
 * <p>负责题库、考试、自动批阅与证书。</p>
 *
 * @author saas
 */
@SpringBootApplication
@EnableFeignClients(basePackages = "com.saas.api.client") // 扫描 saas-api 中的 Feign 客户端
@MapperScan("com.saas.exam.mapper")                         // 扫描本服务的 MyBatis-Plus Mapper
public class ExamApplication {

    public static void main(String[] args) {
        SpringApplication.run(ExamApplication.class, args);
    }
}
