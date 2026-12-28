package com.saas.user.controller;

import com.saas.api.dto.stat.MemberSimpleDTO;
import com.saas.api.dto.stat.MemberStatDTO;
import com.saas.api.dto.tenant.CreateTenantDTO;
import com.saas.api.dto.user.MemberOptionDTO;
import com.saas.api.dto.user.MemberTenantDTO;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.common.exception.BizException;
import com.saas.common.utils.UserContext;
import com.saas.user.domain.dto.JoinDTO;
import com.saas.user.domain.dto.MemberImportDTO;
import com.saas.user.domain.dto.MemberUpdateDTO;
import com.saas.user.domain.dto.ResetPasswordDTO;
import com.saas.user.domain.vo.MemberImportResultVO;
import com.saas.user.domain.vo.MemberVO;
import com.saas.user.service.IMemberService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;

/**
 * 企业成员接口：入企、建企、导入、成员管理、我的企业。
 * <p>带 /internal 前缀的接口仅供服务间调用，网关不向前端开放。</p>
 */
@Api(tags = "企业成员")
@RestController
@RequestMapping("/members")
@RequiredArgsConstructor
public class MemberController {

    private final IMemberService memberService;

    @ApiOperation("用邀请码加入企业")
    @PostMapping("/join")
    public R<MemberVO> join(@Valid @RequestBody JoinDTO dto) {
        return R.ok(memberService.join(dto));
    }

    @ApiOperation("创建企业并成为管理员")
    @PostMapping("/create-enterprise")
    public R<MemberVO> createEnterprise(@RequestBody CreateTenantDTO dto) {
        return R.ok(memberService.createEnterprise(dto));
    }

    @ApiOperation("批量导入成员")
    @PostMapping("/import")
    public R<MemberImportResultVO> importMembers(@Valid @RequestBody MemberImportDTO dto) {
        return R.ok(memberService.importMembers(dto));
    }

    @ApiOperation("重置成员密码")
    @PostMapping("/{id}/reset-password")
    public R<Boolean> resetPassword(@PathVariable("id") Long id,
                                    @Valid @RequestBody ResetPasswordDTO dto) {
        return R.ok(memberService.resetPassword(id, dto));
    }

    /** 内部接口：查询企业成员 ID 列表，可按部门过滤，用于推送任务解析目标员工。 */
    @ApiOperation("查询企业成员id列表")
    @GetMapping("/ids")
    public R<List<Long>> employeeIds(@RequestParam("tenantId") Long tenantId,
                                     @RequestParam(value = "departmentId", required = false) Long departmentId) {
        return R.ok(memberService.employeeIds(tenantId, departmentId));
    }

    @ApiOperation("修改成员资料")
    @PutMapping("/{id}")
    public R<Boolean> update(@PathVariable("id") Long id, @RequestBody MemberUpdateDTO dto) {
        return R.ok(memberService.updateMember(id, dto));
    }

    @ApiOperation("移出成员")
    @DeleteMapping("/{id}")
    public R<Boolean> remove(@PathVariable("id") Long id) {
        return R.ok(memberService.removeMember(id));
    }

    /** 内部接口：查询某用户在某企业中的成员信息（含角色）。 */
    @ApiOperation("查询单个成员（内部调用）")
    @GetMapping("/internal")
    public R<MemberSimpleDTO> internal(@RequestParam("tenantId") Long tenantId,
                                       @RequestParam("userId") Long userId) {
        return R.ok(memberService.getMember(tenantId, userId));
    }

    /**
     * 当前登录用户实际加入的企业。
     * <p>安全约束：只使用令牌中的用户 ID，不接受客户端传入任意用户 ID，防止越权查询。</p>
     */
    @ApiOperation("我的企业列表")
    @GetMapping("/my-tenants")
    public R<List<MemberTenantDTO>> myTenants() {
        Long userId = UserContext.getUser();
        if (userId == null) {
            throw new BizException(401, "请先登录");
        }
        return R.ok(memberService.myTenants(userId));
    }

    /** 内部接口：查询指定用户加入的全部企业，仅供认证服务 Feign 调用。 */
    @ApiOperation("查询用户加入的全部企业（内部调用）")
    @GetMapping("/internal/my-tenants")
    public R<List<MemberTenantDTO>> internalMyTenants(@RequestParam("userId") Long userId) {
        return R.ok(memberService.myTenants(userId));
    }

    /** 推送选人选项：返回用户名、手机号与部门，供前端展示。 */
    @ApiOperation("推送选人选项")
    @GetMapping("/options")
    public R<List<MemberOptionDTO>> memberOptions(@RequestParam("tenantId") Long tenantId) {
        return R.ok(memberService.memberOptions(tenantId));
    }

    @ApiOperation("分页查询本企业成员")
    @GetMapping("/page")
    public R<PageDTO<MemberVO>> pageMembers(PageQuery query) {
        return R.ok(memberService.pageMembers(query));
    }

    /** 内部接口：企业成员与部门统计。 */
    @ApiOperation("企业成员与部门统计")
    @GetMapping("/stats")
    public R<MemberStatDTO> stats(@RequestParam("tenantId") Long tenantId) {
        return R.ok(memberService.stats(tenantId));
    }
}
