package com.saas.course.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.saas.course.domain.po.Course;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * Course Mapper。
 */
public interface CourseMapper extends BaseMapper<Course> {

    /**
     * 按 id 批量查询（忽略多租户，供服务间内部调用）。
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("<script>select * from course where deleted = 0 and id in " +
            "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    List<Course> selectByIdsIgnoreTenant(@Param("ids") List<Long> ids);
}
