package com.saas.media.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.File;

/**
 * 媒体静态资源映射。
 */
@Configuration
public class MediaWebConfig implements WebMvcConfigurer {

    @Value("${saas.media.upload-dir:./uploads/media}")
    private String uploadDir;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        File directory = new File(uploadDir);
        if (!directory.exists()) {
            directory.mkdirs();
        }
        String location = directory.toURI().toString();
        registry.addResourceHandler("/files/**").addResourceLocations(location);
    }
}