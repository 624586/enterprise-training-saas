package com.saas.course;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * 课程服务启动类。
 * <p>负责课程、章节、小节、课件与知识点。</p>
 *
 * @author saas
 */
@SpringBootApplication
@EnableFeignClients(basePackages = "com.saas.api.client") // 扫描 saas-api 中的 Feign 客户端
@MapperScan("com.saas.course.mapper")                         // 扫描本服务的 MyBatis-Plus Mapper
public class CourseApplication {

    public static void main(String[] args) {
        SpringApplication.run(CourseApplication.class, args);
    }
}
