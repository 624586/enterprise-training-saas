package com.saas.auth.controller;

import com.saas.api.dto.auth.TenantAccessDTO;
import com.saas.api.dto.auth.UserAccessContextDTO;
import com.saas.auth.domain.dto.LoginDTO;
import com.saas.auth.domain.vo.LoginVO;
import com.saas.auth.service.IAuthService;
import com.saas.common.domain.R;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;

/**
 * 认证接口：登录、身份上下文、我的企业、退出登录。
 * <p>登录与身份接口由网关白名单放行或仅校验令牌，具体见网关 AuthFilter。</p>
 */
@Api(tags = "认证")
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final IAuthService authService;

    @ApiOperation("登录")
    @PostMapping("/login")
    public R<LoginVO> login(@Valid @RequestBody LoginDTO dto) {
        return R.ok(authService.login(dto));
    }

    /** 当前登录身份、角色与可用企业，前端据此决定进入管理端还是员工端。 */
    @ApiOperation("当前登录上下文")
    @GetMapping("/context")
    public R<UserAccessContextDTO> context() {
        return R.ok(authService.context());
    }

    /** 当前用户实际加入的企业列表。 */
    @ApiOperation("我的企业列表")
    @GetMapping("/tenants")
    public R<List<TenantAccessDTO>> myTenants() {
        return R.ok(authService.myTenants());
    }

    /** 退出登录：删除 Redis 中的 jti，令牌立即失效。 */
    @ApiOperation("退出登录")
    @PostMapping("/logout")
    public R<Void> logout() {
        authService.logout();
        return R.ok();
    }
}
