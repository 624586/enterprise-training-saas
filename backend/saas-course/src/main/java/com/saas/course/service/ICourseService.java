package com.saas.course.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.saas.api.dto.search.CourseSearchDocDTO;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.course.domain.dto.CourseFormDTO;
import com.saas.course.domain.po.Course;
import com.saas.course.domain.vo.CourseDetailVO;
import com.saas.course.domain.vo.CourseVO;

/**
 * 课程业务接口。
 */
public interface ICourseService extends IService<Course> {

    Long createCourse(CourseFormDTO dto);

    PageDTO<CourseVO> pageCourses(PageQuery query);

    CourseDetailVO getCourseDetail(Long id);

    void publish(Long id);

    boolean updateCourse(Long id, CourseFormDTO dto);

    boolean unpublish(Long id);

    boolean deleteCourse(Long id);

    java.util.List<com.saas.api.dto.course.CourseSimpleDTO> listSimple(java.util.List<Long> ids);

    /** 课程包含的小节总数，用于判断学习是否完成。 */
    int countSections(Long courseId);

    java.util.List<CourseSearchDocDTO> searchDocuments(Long tenantId);
}
