package com.saas.promotion.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.saas.promotion.domain.po.ExchangeCode;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 兑换码 Mapper。
 */
public interface ExchangeCodeMapper extends BaseMapper<ExchangeCode> {

    @InterceptorIgnore(tenantLine = "true")
    @Select("select * from exchange_code where code = #{code} " +
            "and (tenant_id = 0 or tenant_id = #{tenantId}) limit 1")
    ExchangeCode findForRedemption(@Param("tenantId") Long tenantId, @Param("code") String code);

    @InterceptorIgnore(tenantLine = "true")
    @Select("select count(*) from exchange_code where code = #{code}")
    long countByCode(@Param("code") String code);

    /** 平台系统管理员分页查看全平台兑换码，并在 SQL 中显式处理状态过滤。 */
    @InterceptorIgnore(tenantLine = "true")
    @Select("<script>select * from exchange_code " +
            "<where><if test='status != null'>status = #{status}</if></where> " +
            "order by create_time desc</script>")
    Page<ExchangeCode> pageAll(@Param("page") Page<ExchangeCode> page,
                               @Param("status") Integer status);

    @InterceptorIgnore(tenantLine = "true")
    @Update("update exchange_code set status = 1, used_time = now(), used_tenant_id = #{tenantId} " +
            "where (tenant_id = 0 or tenant_id = #{tenantId}) and code = #{code} and status = 0 " +
            "and (expire_time is null or expire_time >= now())")
    int redeem(@Param("tenantId") Long tenantId, @Param("code") String code);
}
