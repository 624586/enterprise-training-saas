package com.saas.push.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.saas.push.domain.po.PushTaskDetail;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 推送明细 Mapper。
 */
public interface PushTaskDetailMapper extends BaseMapper<PushTaskDetail> {

    /**
     * 批量写入明细，十万级任务避免逐条 insert。
     */
    @InterceptorIgnore(tenantLine = "true")
    @Insert("<script>" +
            "insert into push_task_detail(id, tenant_id, push_task_id, employee_id, status, create_time, update_time) values " +
            "<foreach collection='list' item='item' separator=','>" +
            "(#{item.id}, #{item.tenantId}, #{item.pushTaskId}, #{item.employeeId}, #{item.status}, now(), now())" +
            "</foreach>" +
            "</script>")
    int insertBatch(@Param("list") List<PushTaskDetail> list);

    /**
     * 条件更新保证消息重复消费时只计一次成功。
     */
    @InterceptorIgnore(tenantLine = "true")
    @Update("update push_task_detail set status = 1, error_msg = null, update_time = now() " +
            "where id = #{detailId} and tenant_id = #{tenantId} and status = 0")
    int markSuccess(@Param("tenantId") Long tenantId, @Param("detailId") Long detailId);

    @InterceptorIgnore(tenantLine = "true")
    @Update("update push_task_detail set status = 2, error_msg = #{errorMsg}, update_time = now() " +
            "where id = #{detailId} and tenant_id = #{tenantId} and status = 0")
    int markFail(@Param("tenantId") Long tenantId, @Param("detailId") Long detailId,
                 @Param("errorMsg") String errorMsg);

    @InterceptorIgnore(tenantLine = "true")
    @Update("update push_task_detail set status = 0, error_msg = null, update_time = now() " +
            "where id = #{detailId} and tenant_id = #{tenantId} and status = 2")
    int resetFailed(@Param("tenantId") Long tenantId, @Param("detailId") Long detailId);

    @InterceptorIgnore(tenantLine = "true")
    @Update("update push_task_detail set status = 3, error_msg = '任务已撤回', update_time = now() " +
            "where push_task_id = #{taskId} and tenant_id = #{tenantId} and status = 0")
    int markPendingWithdrawn(@Param("tenantId") Long tenantId, @Param("taskId") Long taskId);
}
