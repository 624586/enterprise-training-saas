package com.saas.auth.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.saas.auth.domain.po.Role;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 角色 Mapper。
 */
public interface RoleMapper extends BaseMapper<Role> {

    /** 按 id 批量查询角色（忽略租户，供登录上下文聚合） */
    @InterceptorIgnore(tenantLine = "true")
    @Select("<script>select * from role where deleted = 0 and id in " +
            "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    List<Role> selectByIdsIgnoreTenant(@Param("ids") List<Long> ids);
}