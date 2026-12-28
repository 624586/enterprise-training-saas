package com.saas.api.client;

import com.saas.common.domain.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 角色服务 Feign 客户端，调用 saas-auth-service。
 */
@FeignClient(contextId = "role", value = "saas-auth-service")
public interface RoleClient {

    /** 获取或创建企业默认员工角色。 */
    @PostMapping("/roles/default")
    R<Long> getOrCreateDefault(@RequestParam("tenantId") Long tenantId);

    /** 获取或创建企业管理员角色。 */
    @PostMapping("/roles/admin")
    R<Long> getOrCreateAdmin(@RequestParam("tenantId") Long tenantId);
}
