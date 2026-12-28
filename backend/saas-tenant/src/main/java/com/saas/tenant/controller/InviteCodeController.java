package com.saas.tenant.controller;

import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.tenant.domain.dto.InviteCodeFormDTO;
import com.saas.tenant.domain.po.InviteCode;
import com.saas.tenant.domain.vo.InviteCodeVO;
import com.saas.tenant.service.IInviteCodeService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 企业邀请码接口：企业管理员生成邀请码，员工凭码入企。
 */
@Api(tags = "企业邀请码")
@RestController
@RequestMapping("/invite-codes")
@RequiredArgsConstructor
public class InviteCodeController {

    private final IInviteCodeService inviteCodeService;

    @ApiOperation("生成邀请码")
    @PostMapping
    public R<InviteCodeVO> createInviteCode(@RequestBody InviteCodeFormDTO dto) {
        return R.ok(inviteCodeService.createInviteCode(dto));
    }

    @ApiOperation("分页查询邀请码")
    @GetMapping("/page")
    public R<PageDTO<InviteCodeVO>> pageInviteCodes(PageQuery query) {
        return R.ok(inviteCodeService.pageInviteCodes(query));
    }

    /** 校验邀请码是否可用（不占用次数）。 */
    @ApiOperation("校验邀请码")
    @GetMapping("/{code}/validate")
    public R<InviteCode> validateInviteCode(@PathVariable("code") String code) {
        return R.ok(inviteCodeService.validateInviteCode(code));
    }

    /** 使用邀请码：校验通过后原子占用一次使用次数，供用户服务入企时调用。 */
    @ApiOperation("使用邀请码")
    @PostMapping("/{code}/use")
    public R<InviteCode> useInviteCode(@PathVariable("code") String code) {
        return R.ok(inviteCodeService.useInviteCode(code));
    }
}
