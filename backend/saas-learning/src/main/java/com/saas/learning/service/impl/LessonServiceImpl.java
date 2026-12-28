package com.saas.learning.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.saas.api.client.CourseClient;
import com.saas.api.dto.course.CourseSimpleDTO;
import com.saas.common.domain.R;
import com.saas.common.exception.BizException;
import com.saas.common.utils.TenantContext;
import com.saas.common.utils.UserContext;
import com.saas.learning.domain.dto.AssignLessonDTO;
import com.saas.learning.domain.po.Lesson;
import com.saas.learning.domain.vo.LessonVO;
import com.saas.learning.mapper.LessonMapper;
import com.saas.learning.service.ILessonService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 课表业务实现。
 * <p>课表 = 员工与课程的学习任务，同一员工对同一课程只保留一条。
 * 课程名称、封面等展示信息由课程服务提供，这里通过 Feign 回填。</p>
 */
@Service
@RequiredArgsConstructor
public class LessonServiceImpl extends ServiceImpl<LessonMapper, Lesson> implements ILessonService {

    /** 课表来源：1指派 2推送 */
    private static final int SOURCE_ASSIGN = 1;
    private static final int SOURCE_PUSH = 2;
    /** 课表状态：0未开始 */
    private static final int STATUS_NOT_STARTED = 0;

    private final CourseClient courseClient;

    @Override
    public int advanceProgress(Long lessonId, Long sectionId, Integer totalSections, LocalDateTime learnTime) {
        return baseMapper.advanceProgress(lessonId, sectionId, totalSections, learnTime);
    }

    @Override
    @Transactional
    public Long assign(AssignLessonDTO dto) {
        Long tenantId = dto.getTenantId() != null ? dto.getTenantId() : TenantContext.getTenant();
        if (tenantId == null || tenantId == 0) {
            throw new BizException("缺少企业上下文");
        }
        if (dto.getEmployeeId() == null || dto.getCourseId() == null) {
            throw new BizException("员工和课程不能为空");
        }

        // 写入 tenant_id 依赖租户上下文，这里临时设置；结束后清理
        TenantContext.setTenant(tenantId);
        try {
            // 幂等：同一员工同一课程已存在时直接返回已有课表 ID，避免重复指派
            Lesson existing = lambdaQuery()
                    .eq(Lesson::getEmployeeId, dto.getEmployeeId())
                    .eq(Lesson::getCourseId, dto.getCourseId())
                    .one();
            if (existing != null) {
                return existing.getId();
            }

            boolean fromPush = dto.getPushTaskId() != null;
            Lesson lesson = new Lesson()
                    .setTenantId(tenantId)
                    .setEmployeeId(dto.getEmployeeId())
                    .setCourseId(dto.getCourseId())
                    .setSource(fromPush ? SOURCE_PUSH : SOURCE_ASSIGN)
                    .setPushTaskId(dto.getPushTaskId())
                    .setDeadline(dto.getDeadline())
                    .setStatus(STATUS_NOT_STARTED)
                    .setLearnedSections(0);
            save(lesson);
            return lesson.getId();
        } finally {
            TenantContext.removeTenant();
        }
    }

    @Override
    public List<LessonVO> myLessons() {
        Long employeeId = UserContext.getUser();
        if (employeeId == null) {
            throw new BizException(401, "请先登录");
        }

        List<Lesson> lessons = lambdaQuery()
                .eq(Lesson::getEmployeeId, employeeId)
                .orderByDesc(Lesson::getCreateTime)
                .list();
        if (lessons.isEmpty()) {
            return Collections.emptyList();
        }

        // 一次性批量查询课程信息，避免逐条调用课程服务
        List<Long> courseIds = new ArrayList<>();
        for (Lesson lesson : lessons) {
            if (!courseIds.contains(lesson.getCourseId())) {
                courseIds.add(lesson.getCourseId());
            }
        }
        Map<Long, CourseSimpleDTO> courseMap = loadCourseMap(courseIds);

        List<LessonVO> result = new ArrayList<>();
        for (Lesson lesson : lessons) {
            LessonVO vo = new LessonVO();
            BeanUtils.copyProperties(lesson, vo);
            CourseSimpleDTO course = courseMap.get(lesson.getCourseId());
            if (course != null) {
                vo.setCourseName(course.getName());
                vo.setCourseCoverUrl(course.getCoverUrl());
            }
            result.add(vo);
        }
        return result;
    }

    @Override
    public LessonVO getLessonVO(Long id) {
        Lesson lesson = getById(id);
        if (lesson == null) {
            throw new BizException("课表不存在");
        }

        LessonVO vo = new LessonVO();
        BeanUtils.copyProperties(lesson, vo);

        // 详情接口同样需要回填课程名称和封面，避免前端课表详情展示为空
        List<Long> courseIds = Collections.singletonList(lesson.getCourseId());
        CourseSimpleDTO course = loadCourseMap(courseIds).get(lesson.getCourseId());
        if (course != null) {
            vo.setCourseName(course.getName());
            vo.setCourseCoverUrl(course.getCoverUrl());
        }
        return vo;
    }

    /**
     * 调用课程服务查询课程简要信息，并按课程 ID 转为 Map。
     * 课程服务不可用或返回异常时返回空 Map，课表本身仍可正常展示，只是没有课程名称。
     */
    private Map<Long, CourseSimpleDTO> loadCourseMap(List<Long> courseIds) {
        Map<Long, CourseSimpleDTO> courseMap = new HashMap<>();
        R<List<CourseSimpleDTO>> response = courseClient.getSimpleList(courseIds);
        if (response == null || response.getCode() != 200 || response.getData() == null) {
            return courseMap;
        }
        for (CourseSimpleDTO course : response.getData()) {
            if (course.getId() != null) {
                courseMap.put(course.getId(), course);
            }
        }
        return courseMap;
    }
}
