package com.saas.remark;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * 互动服务启动类。
 * <p>负责评论、点赞、举报、私信。</p>
 *
 * @author saas
 */
@SpringBootApplication
@EnableFeignClients(basePackages = "com.saas.api.client") // 扫描 saas-api 中的 Feign 客户端
@MapperScan("com.saas.remark.mapper")                         // 扫描本服务的 MyBatis-Plus Mapper
public class RemarkApplication {

    public static void main(String[] args) {
        SpringApplication.run(RemarkApplication.class, args);
    }
}
