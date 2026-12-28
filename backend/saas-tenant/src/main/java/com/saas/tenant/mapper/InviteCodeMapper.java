package com.saas.tenant.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.saas.tenant.domain.po.InviteCode;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 邀请码 Mapper。
 */
public interface InviteCodeMapper extends BaseMapper<InviteCode> {

    /**
     * 按邀请码查询（忽略多租户，因为此时用户还没有企业上下文）。
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("select * from invite_code where code = #{code} and deleted = 0 limit 1")
    InviteCode selectByCodeIgnoreTenant(@Param("code") String code);

    /**
     * 原子递增使用次数：仅当未超上限时成功。
     */
    @InterceptorIgnore(tenantLine = "true")
    @Update("update invite_code set used_times = used_times + 1 " +
            "where code = #{code} and deleted = 0 and (max_times = 0 or used_times < max_times)")
    int incrementUsedTimes(@Param("code") String code);
}
