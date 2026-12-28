package com.saas.api.client;

import com.saas.api.dto.stat.MemberSimpleDTO;
import com.saas.api.dto.stat.MemberStatDTO;
import com.saas.api.dto.user.MemberOptionDTO;
import com.saas.api.dto.user.MemberTenantDTO;
import com.saas.common.domain.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * 企业成员 Feign 客户端，调用 saas-user-service。
 */
@FeignClient(contextId = "member", value = "saas-user-service")
public interface MemberClient {

    /** 查询企业成员 ID 列表，可按部门过滤。 */
    @GetMapping("/members/ids")
    R<List<Long>> employeeIds(@RequestParam("tenantId") Long tenantId,
                              @RequestParam(value = "departmentId", required = false) Long departmentId);

    /** 企业成员与部门统计。 */
    @GetMapping("/members/stats")
    R<MemberStatDTO> stats(@RequestParam("tenantId") Long tenantId);

    /** 查询某用户在指定企业中的成员信息（含角色）。 */
    @GetMapping("/members/internal")
    R<MemberSimpleDTO> getMember(@RequestParam("tenantId") Long tenantId,
                                 @RequestParam("userId") Long userId);

    /** 推送选人选项：用户名、手机号与部门。 */
    @GetMapping("/members/options")
    R<List<MemberOptionDTO>> memberOptions(@RequestParam("tenantId") Long tenantId);

    /** 查询某用户加入的全部企业上下文，供认证服务组装可进入的企业列表。 */
    @GetMapping("/members/internal/my-tenants")
    R<List<MemberTenantDTO>> myTenants(@RequestParam("userId") Long userId);
}
