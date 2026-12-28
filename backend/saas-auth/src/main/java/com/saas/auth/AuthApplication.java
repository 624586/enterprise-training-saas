package com.saas.auth;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * 认证鉴权服务启动类。
 * <p>负责登录、Token 签发与校验、权限。</p>
 *
 * @author saas
 */
@SpringBootApplication
@EnableFeignClients(basePackages = "com.saas.api.client") // 扫描 saas-api 中的 Feign 客户端
@MapperScan("com.saas.auth.mapper")                         // 扫描本服务的 MyBatis-Plus Mapper
public class AuthApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuthApplication.class, args);
    }
}
