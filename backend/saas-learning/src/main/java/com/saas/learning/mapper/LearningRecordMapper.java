package com.saas.learning.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.saas.learning.domain.po.LearningRecord;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

/**
 * LearningRecord Mapper。
 */
public interface LearningRecordMapper extends BaseMapper<LearningRecord> {

    /** 统计最近活跃学员数（忽略多租户，供数据服务内部调用） */
    @InterceptorIgnore(tenantLine = "true")
    @Select("select count(distinct employee_id) from learning_record " +
            "where tenant_id = #{tenantId} and deleted = 0 and update_time >= #{since}")
    Long countActiveEmployees(@Param("tenantId") Long tenantId,
                              @Param("since") LocalDateTime since);

    /** 统计累计学习时长（忽略多租户，供数据服务内部调用） */
    @InterceptorIgnore(tenantLine = "true")
    @Select("select coalesce(sum(duration), 0) from learning_record " +
            "where tenant_id = #{tenantId} and deleted = 0")
    Long sumLearningDuration(@Param("tenantId") Long tenantId);
}