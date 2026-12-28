package com.saas.learning.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.saas.api.dto.learning.TenantPointsSummaryDTO;
import com.saas.learning.domain.po.PointsRecord;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * PointsRecord Mapper。
 */
public interface PointsRecordMapper extends BaseMapper<PointsRecord> {

    /** 企业管理员看板使用，只汇总课表完成产生的积分。 */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT COALESCE(SUM(points), 0) FROM points_record "
            + "WHERE tenant_id = #{tenantId} AND type = #{type}")
    Long sumLessonCompletionPoints(@Param("tenantId") Long tenantId, @Param("type") Integer type);

    /** 平台管理员按企业批量读取积分总数。 */
    @InterceptorIgnore(tenantLine = "true")
    @Select({
            "<script>",
            "SELECT tenant_id AS tenantId, COALESCE(SUM(points), 0) AS totalPoints ",
            "FROM points_record WHERE type = #{type} AND tenant_id IN ",
            "<foreach collection='tenantIds' item='tenantId' open='(' separator=',' close=')'>",
            "#{tenantId}",
            "</foreach>",
            "GROUP BY tenant_id",
            "</script>"
    })
    List<TenantPointsSummaryDTO> sumLessonCompletionPointsByTenants(
            @Param("tenantIds") List<Long> tenantIds, @Param("type") Integer type);
}
