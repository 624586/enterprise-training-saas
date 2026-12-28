package com.saas.platform.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.saas.platform.domain.po.PlatformAuditLog;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** 平台全局审计记录 Mapper。所有跨企业条件均在 SQL 中显式指定。 */
public interface PlatformAuditLogMapper extends BaseMapper<PlatformAuditLog> {

    @InterceptorIgnore(tenantLine = "true")
    @Insert("INSERT INTO platform_audit_log "
            + "(id, tenant_id, operator_id, operator_role, action, resource_type, resource_id, status, summary, "
            + "create_time, update_time, deleted) "
            + "VALUES (#{id}, #{tenantId}, #{operatorId}, #{operatorRole}, #{action}, #{resourceType}, "
            + "#{resourceId}, #{status}, #{summary}, NOW(), NOW(), 0)")
    int insertAudit(PlatformAuditLog record);

    @InterceptorIgnore(tenantLine = "true")
    @Update("UPDATE platform_audit_log SET status = #{status}, update_time = NOW() "
            + "WHERE id = #{id} AND deleted = 0")
    int updateAuditStatus(@Param("id") Long id, @Param("status") Integer status);

    /** 平台管理员跨企业查询审计记录；租户过滤由请求参数显式控制。 */
    @InterceptorIgnore(tenantLine = "true")
    @Select({"<script>",
            "SELECT id, tenant_id AS tenantId, operator_id AS operatorId, operator_role AS operatorRole,",
            "action, resource_type AS resourceType, resource_id AS resourceId, status, summary,",
            "create_time AS createTime, update_time AS updateTime, deleted",
            "FROM platform_audit_log WHERE deleted = 0",
            "<if test='tenantId != null'> AND tenant_id = #{tenantId}</if>",
            "<if test='operatorId != null'> AND operator_id = #{operatorId}</if>",
            "<if test='action != null and action.length() > 0'> AND action = #{action}</if>",
            "<if test='resourceId != null and resourceId.length() > 0'> AND resource_id = #{resourceId}</if>",
            "ORDER BY create_time DESC, id DESC",
            "</script>"})
    IPage<PlatformAuditLog> selectAuditPage(Page<PlatformAuditLog> page,
                                            @Param("tenantId") Long tenantId,
                                            @Param("operatorId") Long operatorId,
                                            @Param("action") String action,
                                            @Param("resourceId") String resourceId);
}
