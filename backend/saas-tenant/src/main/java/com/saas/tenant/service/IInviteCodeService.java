package com.saas.tenant.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.tenant.domain.dto.InviteCodeFormDTO;
import com.saas.tenant.domain.po.InviteCode;
import com.saas.tenant.domain.vo.InviteCodeVO;

/**
 * 邀请码业务接口。
 */
public interface IInviteCodeService extends IService<InviteCode> {

    /** 生成邀请码（当前企业管理员） */
    InviteCodeVO createInviteCode(InviteCodeFormDTO dto);

    /** 分页查询邀请码 */
    PageDTO<InviteCodeVO> pageInviteCodes(PageQuery query);

    /** 校验邀请码（供用户入企调用） */
    InviteCode validateInviteCode(String code);

    /** 使用邀请码（校验并原子占用一次） */
    InviteCode useInviteCode(String code);
}
