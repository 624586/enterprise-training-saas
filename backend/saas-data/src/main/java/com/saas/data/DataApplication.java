package com.saas.data;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * 数据服务启动类。
 * <p>负责学习看板、报表与统计。</p>
 *
 * @author saas
 */
@SpringBootApplication
@EnableFeignClients(basePackages = "com.saas.api.client") // 扫描 saas-api 中的 Feign 客户端
@MapperScan("com.saas.data.mapper")                         // 扫描本服务的 MyBatis-Plus Mapper
public class DataApplication {

    public static void main(String[] args) {
        SpringApplication.run(DataApplication.class, args);
    }
}
