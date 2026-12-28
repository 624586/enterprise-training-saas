package com.saas.push.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.saas.push.domain.po.PushTask;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 推送任务 Mapper。
 */
public interface PushTaskMapper extends BaseMapper<PushTask> {

    @InterceptorIgnore(tenantLine = "true")
    @Update("update push_task set success = success + 1, update_time = now() where id = #{taskId} and tenant_id = #{tenantId}")
    int incSuccess(@Param("tenantId") Long tenantId, @Param("taskId") Long taskId);

    @InterceptorIgnore(tenantLine = "true")
    @Update("update push_task set fail = fail + 1, update_time = now() where id = #{taskId} and tenant_id = #{tenantId}")
    int incFail(@Param("tenantId") Long tenantId, @Param("taskId") Long taskId);

    @InterceptorIgnore(tenantLine = "true")
    @Update("update push_task set status = #{status}, update_time = now() where id = #{taskId} and tenant_id = #{tenantId}")
    int updateStatus(@Param("tenantId") Long tenantId, @Param("taskId") Long taskId, @Param("status") Integer status);

    @InterceptorIgnore(tenantLine = "true")
    @Update("update push_task set success = #{success}, fail = #{fail}, status = #{status}, update_time = now() " +
            "where id = #{taskId} and tenant_id = #{tenantId}")
    int updateCounts(@Param("tenantId") Long tenantId,
                     @Param("taskId") Long taskId,
                     @Param("success") Long success,
                     @Param("fail") Long fail,
                     @Param("status") Integer status);
}
