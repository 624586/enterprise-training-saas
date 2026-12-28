package com.saas.user.controller;

import com.saas.api.dto.platform.PlatformUserDTO;
import com.saas.api.dto.user.UserAuthDTO;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.user.domain.dto.EmployeeRegisterDTO;
import com.saas.user.domain.dto.EnterpriseApplyDTO;
import com.saas.user.domain.dto.EnterpriseCompanyDTO;
import com.saas.user.domain.dto.RegisterDTO;
import com.saas.user.domain.vo.MemberVO;
import com.saas.api.dto.user.EnterpriseApplicationVO;
import com.saas.user.service.IEnterpriseApplicationService;
import com.saas.user.domain.vo.UserVO;
import com.saas.user.service.IUserService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

/**
 * 用户接口：注册、用户信息查询，以及平台账号管理（内部接口）。
 */
@Api(tags = "用户")
@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {

    private final IUserService userService;
    private final IEnterpriseApplicationService enterpriseApplicationService;

    @ApiOperation("用户注册")
    @PostMapping("/register")
    public R<Long> register(@Valid @RequestBody RegisterDTO dto) {
        return R.ok(userService.register(dto));
    }

    /**
     * 企业管理员注册：同时提交账号与企业入驻申请。
     * 审核通过前不会创建企业，返回的是申请 ID。
     */
    @ApiOperation("企业管理员注册并提交入驻申请")
    @PostMapping("/register-admin")
    public R<Long> registerAdmin(@Valid @RequestBody EnterpriseApplyDTO dto) {
        return R.ok(enterpriseApplicationService.submit(dto));
    }

    /** 员工注册：创建账号并凭邀请码直接加入企业。 */
    @ApiOperation("员工注册并加入企业")
    @PostMapping("/register-employee")
    public R<MemberVO> registerEmployee(@Valid @RequestBody EmployeeRegisterDTO dto) {
        return R.ok(enterpriseApplicationService.registerEmployee(dto));
    }

    /** 已登录用户提交入驻申请（驳回后重新提交也走这里）。 */
    @ApiOperation("提交入驻申请")
    @PostMapping("/enterprise-application")
    public R<Long> submitEnterpriseApplication(@Valid @RequestBody EnterpriseCompanyDTO dto) {
        return R.ok(enterpriseApplicationService.submitForCurrentUser(dto));
    }

    /** 当前用户最近一次企业入驻申请，用于注册后展示审核状态。 */
    @ApiOperation("我的入驻申请")
    @GetMapping("/enterprise-application/my")
    public R<EnterpriseApplicationVO> myEnterpriseApplication() {
        return R.ok(enterpriseApplicationService.myApplication());
    }

    /** 平台端入驻申请分页（内部接口）。 */
    @ApiOperation("平台入驻申请分页")
    @GetMapping("/internal/platform/applications/page")
    public R<PageDTO<EnterpriseApplicationVO>> applicationPage(
            PageQuery query,
            @RequestParam(value = "status", required = false) Integer status,
            @RequestParam(value = "keyword", required = false) String keyword) {
        return R.ok(enterpriseApplicationService.page(query, status, keyword));
    }

    /** 平台审核通过：创建企业并绑定申请人为企业管理员。 */
    @ApiOperation("审核通过入驻申请")
    @PostMapping("/internal/platform/applications/{id}/approve")
    public R<Long> approveApplication(@PathVariable("id") Long id,
                                      @RequestParam(value = "reviewBy", required = false) Long reviewBy) {
        return R.ok(enterpriseApplicationService.approve(id, reviewBy));
    }

    /** 平台为指定用户创建企业并绑定管理员（内部接口）。 */
    @ApiOperation("平台为指定用户建企")
    @PostMapping("/internal/platform/tenants/create-for-user")
    public R<Long> createTenantForUser(@RequestParam("userId") Long userId,
                                       @RequestParam("name") String name,
                                       @RequestParam("code") String code,
                                       @RequestParam(value = "contactName", required = false) String contactName,
                                       @RequestParam(value = "contactPhone", required = false) String contactPhone) {
        return R.ok(enterpriseApplicationService.createTenantForUser(userId, name, code, contactName, contactPhone));
    }

    /** 平台驳回入驻申请，需要填写原因。 */
    @ApiOperation("驳回入驻申请")
    @PostMapping("/internal/platform/applications/{id}/reject")
    public R<Boolean> rejectApplication(@PathVariable("id") Long id,
                                        @RequestParam("reason") String reason,
                                        @RequestParam(value = "reviewBy", required = false) Long reviewBy) {
        return R.ok(enterpriseApplicationService.reject(id, reason, reviewBy));
    }

    @ApiOperation("查询用户信息")
    @GetMapping("/{id}")
    public R<UserVO> getUser(@PathVariable("id") Long id) {
        return R.ok(userService.getUserVO(id));
    }

    @ApiOperation("平台账号分页")
    @GetMapping("/internal/platform/page")
    public R<PageDTO<PlatformUserDTO>> platformUsers(
            PageQuery query,
            @RequestParam(value = "keyword", required = false) String keyword) {
        return R.ok(userService.platformUsers(query, keyword));
    }

    @ApiOperation("修改平台角色")
    @PutMapping("/internal/platform/{id}/role")
    public R<Boolean> updatePlatformRole(@PathVariable("id") Long id,
                                         @RequestParam("role") String role) {
        return R.ok(userService.updatePlatformRole(id, role));
    }

    /** 平台端启用或禁用账号，禁用后该账号的令牌立即失效。 */
    @ApiOperation("启用或禁用账号")
    @PutMapping("/internal/platform/{id}/status")
    public R<Boolean> updateUserStatus(@PathVariable("id") Long id,
                                       @RequestParam("status") Integer status) {
        return R.ok(userService.updateUserStatus(id, status));
    }

    /** 内部接口：登录时按手机号查询认证信息（含密码哈希），仅认证服务调用。 */
    @ApiOperation("按手机号查询认证信息")
    @GetMapping("/phone/{phone}")
    public R<UserAuthDTO> getByPhone(@PathVariable("phone") String phone) {
        return R.ok(userService.getAuthInfoByPhone(phone));
    }
}
