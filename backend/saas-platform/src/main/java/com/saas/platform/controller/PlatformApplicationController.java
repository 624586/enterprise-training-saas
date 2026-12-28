package com.saas.platform.controller;

import com.saas.api.client.UserClient;
import com.saas.api.dto.user.EnterpriseApplicationVO;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.common.utils.UserContext;
import com.saas.platform.service.PlatformAuditLogService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 平台企业入驻审核：查看申请，审核通过后由用户服务创建企业并绑定管理员。
 */
@Api(tags = "平台入驻审核")
@RestController
@RequestMapping("/applications")
@RequiredArgsConstructor
public class PlatformApplicationController {

    private final UserClient userClient;
    private final PlatformAuditLogService auditLogService;

    @ApiOperation("入驻申请分页")
    @GetMapping("/page")
    public R<PageDTO<EnterpriseApplicationVO>> page(
            PageQuery query,
            @RequestParam(value = "status", required = false) Integer status,
            @RequestParam(value = "keyword", required = false) String keyword) {
        return userClient.enterpriseApplications(query.getPageNo(), query.getPageSize(), status, keyword);
    }

    @ApiOperation("审核通过")
    @PostMapping("/{id}/approve")
    public R<Long> approve(@PathVariable("id") Long id,
                           @RequestHeader(value = "platform-role", required = false) String platformRole) {
        return auditLogService.execute("application.approve", "enterprise_application", String.valueOf(id), null,
                platformRole, "企业入驻申请审核通过", () ->
                        userClient.approveEnterpriseApplication(id, UserContext.getUser()));
    }

    @ApiOperation("驳回申请")
    @PostMapping("/{id}/reject")
    public R<Boolean> reject(@PathVariable("id") Long id,
                             @RequestParam("reason") String reason,
                             @RequestHeader(value = "platform-role", required = false) String platformRole) {
        return auditLogService.execute("application.reject", "enterprise_application", String.valueOf(id), null,
                platformRole, "企业入驻申请被驳回", () ->
                        userClient.rejectEnterpriseApplication(id, reason, UserContext.getUser()));
    }
}
