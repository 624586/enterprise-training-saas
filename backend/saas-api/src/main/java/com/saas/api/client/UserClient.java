package com.saas.api.client;

import com.saas.api.dto.platform.PlatformUserDTO;
import com.saas.api.dto.user.EnterpriseApplicationVO;
import com.saas.api.dto.user.UserAuthDTO;
import com.saas.api.dto.user.UserProfileDTO;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 用户服务 Feign 客户端，调用 saas-user-service。
 * <p>注意：getByPhone 返回密码哈希，仅供认证服务使用。网关侧已配置拦截规则，禁止经网关访问该路径。</p>
 */
@FeignClient(contextId = "user", value = "saas-user-service")
public interface UserClient {

    /** 按手机号查询认证信息（含密码哈希），仅认证服务调用。 */
    @GetMapping("/users/phone/{phone}")
    R<UserAuthDTO> getByPhone(@PathVariable("phone") String phone);

    /** 平台端账号分页（内部接口）。 */
    @GetMapping("/users/internal/platform/page")
    R<PageDTO<PlatformUserDTO>> platformUsers(@RequestParam("pageNo") Integer pageNo,
                                              @RequestParam("pageSize") Integer pageSize,
                                              @RequestParam(value = "keyword", required = false) String keyword);

    /** 平台端修改账号的平台角色（内部接口）。 */
    @PutMapping("/users/internal/platform/{id}/role")
    R<Boolean> updatePlatformRole(@PathVariable("id") Long id, @RequestParam("role") String role);

    /** 平台端启用或禁用账号（内部接口）。 */
    @PutMapping("/users/internal/platform/{id}/status")
    R<Boolean> updateUserStatus(@PathVariable("id") Long id, @RequestParam("status") Integer status);

    /** 平台端入驻申请分页（内部接口）。 */
    @GetMapping("/users/internal/platform/applications/page")
    R<PageDTO<EnterpriseApplicationVO>> enterpriseApplications(
            @RequestParam("pageNo") Integer pageNo,
            @RequestParam("pageSize") Integer pageSize,
            @RequestParam(value = "status", required = false) Integer status,
            @RequestParam(value = "keyword", required = false) String keyword);

    /** 平台审核通过入驻申请，返回新建的企业 ID。 */
    @PostMapping("/users/internal/platform/applications/{id}/approve")
    R<Long> approveEnterpriseApplication(@PathVariable("id") Long id,
                                         @RequestParam("reviewBy") Long reviewBy);

    /** 平台为指定用户创建企业并绑定管理员（内部接口）。 */
    @PostMapping("/users/internal/platform/tenants/create-for-user")
    R<Long> createTenantForUser(@RequestParam("userId") Long userId,
                                @RequestParam("name") String name,
                                @RequestParam("code") String code,
                                @RequestParam(value = "contactName", required = false) String contactName,
                                @RequestParam(value = "contactPhone", required = false) String contactPhone);

    /** 平台驳回入驻申请。 */
    @PostMapping("/users/internal/platform/applications/{id}/reject")
    R<Boolean> rejectEnterpriseApplication(@PathVariable("id") Long id,
                                           @RequestParam("reason") String reason,
                                           @RequestParam("reviewBy") Long reviewBy);
    /** 查询用户简要资料。 */
    @GetMapping("/users/{id}")
    R<UserProfileDTO> getProfile(@PathVariable("id") Long id);
}
