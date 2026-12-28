package com.saas.user.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.saas.api.dto.stat.DepartmentMemberStatDTO;
import com.saas.api.dto.user.MemberOptionDTO;
import com.saas.api.dto.user.MemberTenantDTO;
import com.saas.api.dto.stat.MemberSimpleDTO;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import com.saas.user.domain.po.Member;

/**
 * 企业成员 Mapper。
 */
public interface MemberMapper extends BaseMapper<Member> {

    /** 查询企业成员 id（忽略多租户，供内部调用） */
    @InterceptorIgnore(tenantLine = "true")
    @Select("<script>select user_id from member where deleted = 0 and status = 1 and tenant_id = #{tenantId} " +
            "<if test='departmentId != null'> and department_id = #{departmentId} </if></script>")
    List<Long> selectEmployeeIds(@Param("tenantId") Long tenantId,
                                 @Param("departmentId") Long departmentId);

    /** 查询成员简要信息（忽略多租户，供数据服务聚合） */
    @InterceptorIgnore(tenantLine = "true")
    @Select("select m.user_id as userId, u.name as name, m.department_id as departmentId, " +
            "d.name as departmentName from member m " +
            "left join `user` u on u.id = m.user_id and u.deleted = 0 " +
            "left join department d on d.id = m.department_id and d.deleted = 0 " +
            "where m.tenant_id = #{tenantId} and m.deleted = 0 and m.status = 1")
    List<MemberSimpleDTO> selectMemberStats(@Param("tenantId") Long tenantId);

    /** 查询单个成员信息（忽略多租户，供认证服务使用） */
    @InterceptorIgnore(tenantLine = "true")
    @Select("select m.user_id as userId, u.name as name, m.department_id as departmentId, " +
            "d.name as departmentName, m.role_id as roleId from member m " +
            "left join `user` u on u.id = m.user_id and u.deleted = 0 " +
            "left join department d on d.id = m.department_id and d.deleted = 0 " +
            "where m.tenant_id = #{tenantId} and m.user_id = #{userId} " +
            "and m.deleted = 0 and m.status = 1 limit 1")
    MemberSimpleDTO selectMemberInfo(@Param("tenantId") Long tenantId, @Param("userId") Long userId);

    /** 查询推送选人选项：用户名、手机号与部门（忽略多租户，供内部调用） */
    @InterceptorIgnore(tenantLine = "true")
    @Select("select m.user_id as userId, u.name as name, u.phone as phone, m.department_id as departmentId, " +
            "ifnull(d.name, '未分配') as departmentName from member m " +
            "left join `user` u on u.id = m.user_id and u.deleted = 0 " +
            "left join department d on d.id = m.department_id and d.deleted = 0 " +
            "where m.tenant_id = #{tenantId} and m.deleted = 0 and m.status = 1 order by m.create_time asc")
    List<MemberOptionDTO> selectMemberOptions(@Param("tenantId") Long tenantId);

    /** 查询用户加入的全部企业上下文（忽略多租户，供认证服务使用） */
    @InterceptorIgnore(tenantLine = "true")
    @Select("select tenant_id as tenantId, role_id as roleId from member " +
            "where user_id = #{userId} and deleted = 0 and status = 1 order by join_time asc")
    List<MemberTenantDTO> selectTenantContexts(@Param("userId") Long userId);

    /** 查询部门成员数（忽略多租户，供数据服务聚合） */
    @InterceptorIgnore(tenantLine = "true")
    @Select("select m.department_id as departmentId, ifnull(d.name, '未分配') as departmentName, " +
            "count(*) as memberCount from member m " +
            "left join department d on d.id = m.department_id and d.deleted = 0 " +
            "where m.tenant_id = #{tenantId} and m.deleted = 0 and m.status = 1 " +
            "group by m.department_id, d.name order by memberCount desc")
    List<DepartmentMemberStatDTO> selectDepartmentStats(@Param("tenantId") Long tenantId);
}