package com.saas.course.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.saas.api.dto.course.CourseSimpleDTO;
import com.saas.api.dto.search.CourseSearchDocDTO;
import com.saas.api.dto.search.SectionSearchDTO;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.common.exception.BizException;
import com.saas.common.utils.TenantContext;
import com.saas.common.utils.UserContext;
import com.saas.course.domain.dto.CourseFormDTO;
import com.saas.course.domain.po.Course;
import com.saas.course.domain.po.Section;
import com.saas.course.domain.vo.ChapterVO;
import com.saas.course.domain.vo.CourseDetailVO;
import com.saas.course.domain.vo.CourseVO;
import com.saas.course.mapper.CourseMapper;
import com.saas.course.mapper.SectionMapper;
import com.saas.course.service.IChapterService;
import com.saas.course.service.ICourseService;
import com.saas.course.service.ISectionService;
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
import java.util.Objects;

/**
 * 课程业务实现。
 * <p>课程状态：0草稿 1已下架 2已发布。只有已发布的课程才会出现在员工端和搜索索引中。</p>
 */
@Service
@RequiredArgsConstructor
public class CourseServiceImpl extends ServiceImpl<CourseMapper, Course> implements ICourseService {

    /** 课程状态 */
    private static final int STATUS_DRAFT = 0;
    private static final int STATUS_OFFLINE = 1;
    private static final int STATUS_PUBLISHED = 2;

    private final IChapterService chapterService;
    private final ISectionService sectionService;
    private final SectionMapper sectionMapper;

    @Override
    public int countSections(Long courseId) {
        return Math.toIntExact(sectionMapper.countByCourseIdIgnoreTenant(courseId));
    }

    // ==================== 增删改查 ====================

    @Override
    @Transactional
    public Long createCourse(CourseFormDTO dto) {
        Long tenantId = TenantContext.getTenant();
        if (tenantId == null || tenantId == 0) {
            throw new BizException("缺少企业上下文");
        }
        Course course = new Course()
                .setTenantId(tenantId)
                .setName(dto.getName())
                .setCoverUrl(dto.getCoverUrl())
                .setIntro(dto.getIntro())
                .setStatus(STATUS_DRAFT)
                .setCreateBy(UserContext.getUser());
        save(course);
        return course.getId();
    }

    @Override
    public PageDTO<CourseVO> pageCourses(PageQuery query) {
        Page<Course> page = lambdaQuery()
                .orderByDesc(Course::getCreateTime)
                .page(new Page<>(query.getPageNo(), query.getPageSize()));

        List<CourseVO> list = new ArrayList<>();
        for (Course course : page.getRecords()) {
            CourseVO vo = new CourseVO();
            BeanUtils.copyProperties(course, vo);
            list.add(vo);
        }
        return new PageDTO<>(page.getTotal(), page.getPages(), list);
    }

    @Override
    public CourseDetailVO getCourseDetail(Long id) {
        Course course = requireCourse(id);
        CourseDetailVO vo = new CourseDetailVO();
        BeanUtils.copyProperties(course, vo);

        List<ChapterVO> chapters = chapterService.listByCourse(id);
        vo.setChapters(chapters);
        return vo;
    }

    @Override
    public boolean updateCourse(Long id, CourseFormDTO dto) {
        Course course = requireCourse(id);
        course.setName(dto.getName())
                .setCoverUrl(dto.getCoverUrl())
                .setIntro(dto.getIntro());
        return updateById(course);
    }

    @Override
    public boolean deleteCourse(Long id) {
        Course course = requireCourse(id);
        // 已发布的课程可能已被员工学习，必须先下架才能删除
        if (Objects.equals(course.getStatus(), STATUS_PUBLISHED)) {
            throw new BizException("已发布课程请先下架");
        }
        return removeById(id);
    }

    // ==================== 发布与下架 ====================

    @Override
    @Transactional
    public void publish(Long id) {
        Course course = requireCourse(id);
        course.setStatus(STATUS_PUBLISHED).setPublishTime(LocalDateTime.now());
        updateById(course);
    }

    @Override
    public boolean unpublish(Long id) {
        Course course = requireCourse(id);
        if (!Objects.equals(course.getStatus(), STATUS_PUBLISHED)) {
            throw new BizException("课程尚未发布");
        }
        course.setStatus(STATUS_OFFLINE);
        return updateById(course);
    }

    private Course requireCourse(Long id) {
        Course course = getById(id);
        if (course == null) {
            throw new BizException("课程不存在");
        }
        return course;
    }

    // ==================== 搜索与简要信息（供其他服务调用） ====================

    /**
     * 构建搜索索引文档：所有已发布课程及其小节。
     * <p>由搜索服务定时拉取，调用时临时切换到指定企业的租户上下文，结束后还原。</p>
     */
    @Override
    public List<CourseSearchDocDTO> searchDocuments(Long tenantId) {
        Long previousTenant = TenantContext.getTenant();
        boolean hasTargetTenant = tenantId != null && tenantId != 0;
        if (hasTargetTenant) {
            TenantContext.setTenant(tenantId);
        }
        try {
            return buildSearchDocuments();
        } finally {
            restoreTenant(previousTenant);
        }
    }

    private List<CourseSearchDocDTO> buildSearchDocuments() {
        List<Course> courses = lambdaQuery()
                .eq(Course::getStatus, STATUS_PUBLISHED)
                .orderByDesc(Course::getPublishTime)
                .list();
        if (courses.isEmpty()) {
            return Collections.emptyList();
        }

        List<Long> courseIds = new ArrayList<>();
        for (Course course : courses) {
            courseIds.add(course.getId());
        }
        Map<Long, List<Section>> sectionsByCourse = loadSectionsGroupedByCourse(courseIds);

        List<CourseSearchDocDTO> documents = new ArrayList<>();
        for (Course course : courses) {
            CourseSearchDocDTO doc = new CourseSearchDocDTO();
            doc.setCourseId(course.getId());
            doc.setCourseName(course.getName());
            doc.setCoverUrl(course.getCoverUrl());
            doc.setIntro(course.getIntro());
            doc.setSections(toSectionDocs(sectionsByCourse.getOrDefault(course.getId(), Collections.emptyList())));
            documents.add(doc);
        }
        return documents;
    }

    /** 一次查询所有课程的小节，并按课程 ID 分组，小节按 sort 升序。 */
    private Map<Long, List<Section>> loadSectionsGroupedByCourse(List<Long> courseIds) {
        List<Section> sections = sectionService.lambdaQuery()
                .in(Section::getCourseId, courseIds)
                .orderByAsc(Section::getSort)
                .list();

        Map<Long, List<Section>> grouped = new HashMap<>();
        for (Section section : sections) {
            grouped.computeIfAbsent(section.getCourseId(), key -> new ArrayList<>()).add(section);
        }
        return grouped;
    }

    private List<SectionSearchDTO> toSectionDocs(List<Section> sections) {
        List<SectionSearchDTO> result = new ArrayList<>();
        for (Section section : sections) {
            SectionSearchDTO item = new SectionSearchDTO();
            item.setSectionId(section.getId());
            item.setName(section.getName());
            item.setType(section.getType());
            item.setDuration(section.getDuration());
            result.add(item);
        }
        return result;
    }

    /** 还原切换前的租户上下文：切换前无租户则清空，否则恢复原值。 */
    private void restoreTenant(Long previousTenant) {
        if (previousTenant == null) {
            TenantContext.removeTenant();
        } else {
            TenantContext.setTenant(previousTenant);
        }
    }

    /**
     * 按 ID 批量查询课程简要信息，忽略租户条件（课表服务跨租户回填课程名称时使用）。
     */
    @Override
    public List<CourseSimpleDTO> listSimple(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        List<Course> courses = baseMapper.selectByIdsIgnoreTenant(ids);
        List<CourseSimpleDTO> result = new ArrayList<>();
        for (Course course : courses) {
            CourseSimpleDTO dto = new CourseSimpleDTO();
            dto.setId(course.getId());
            dto.setName(course.getName());
            dto.setCoverUrl(course.getCoverUrl());
            dto.setStatus(course.getStatus());
            result.add(dto);
        }
        return result;
    }
}
