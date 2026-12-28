package com.saas.common.config;

import com.saas.common.advice.CommonExceptionAdvice;
import com.saas.common.interceptor.TenantUserInterceptor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web 公共自动装配：注册用户与企业上下文拦截器、全局异常处理。
 * <p>仅在 Servlet 应用中生效，网关基于 WebFlux，不会加载这些配置。</p>
 */
@Configuration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class CommonAutoConfiguration {

    @Bean
    public TenantUserInterceptor tenantUserInterceptor() {
        return new TenantUserInterceptor();
    }

    /** 拦截所有路径，解析请求头中的用户与企业信息。 */
    @Bean
    public WebMvcConfigurer tenantWebMvcConfigurer(TenantUserInterceptor tenantUserInterceptor) {
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(InterceptorRegistry registry) {
                registry.addInterceptor(tenantUserInterceptor).addPathPatterns("/**");
            }
        };
    }

    @Bean
    public CommonExceptionAdvice commonExceptionAdvice() {
        return new CommonExceptionAdvice();
    }
}
