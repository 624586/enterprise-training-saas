package com.saas.course.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.saas.course.domain.po.Section;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * Section Mapper。
 */
public interface SectionMapper extends BaseMapper<Section> {

    /** 统计课程小节数（忽略多租户，供服务间调用）。 */
    @InterceptorIgnore(tenantLine = "true")
    @Select("select count(*) from section where course_id = #{courseId} and deleted = 0")
    long countByCourseIdIgnoreTenant(@Param("courseId") Long courseId);
}
