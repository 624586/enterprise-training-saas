package com.saas.course.controller;

import com.saas.api.dto.course.CourseSimpleDTO;
import com.saas.api.dto.search.CourseSearchDocDTO;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.course.domain.dto.CourseFormDTO;
import com.saas.course.domain.vo.CourseDetailVO;
import com.saas.course.domain.vo.CourseVO;
import com.saas.course.service.ICourseService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;

/**
 * 课程接口：课程的增删改查、发布与下架。
 * <p>对其他服务暴露的接口（简要信息、搜索文档）同样放在本类中，供 Feign 调用。</p>
 */
@Api(tags = "课程")
@RestController
@RequestMapping("/courses")
@RequiredArgsConstructor
public class CourseController {

    private final ICourseService courseService;

    @ApiOperation("创建课程")
    @PostMapping
    public R<Long> createCourse(@Valid @RequestBody CourseFormDTO dto) {
        return R.ok(courseService.createCourse(dto));
    }

    @ApiOperation("分页查询课程")
    @GetMapping("/page")
    public R<PageDTO<CourseVO>> pageCourses(PageQuery query) {
        return R.ok(courseService.pageCourses(query));
    }

    @ApiOperation("课程详情")
    @GetMapping("/{id}")
    public R<CourseDetailVO> getCourseDetail(@PathVariable("id") Long id) {
        return R.ok(courseService.getCourseDetail(id));
    }

    @ApiOperation("编辑课程")
    @PutMapping("/{id}")
    public R<Boolean> updateCourse(@PathVariable("id") Long id, @Valid @RequestBody CourseFormDTO dto) {
        return R.ok(courseService.updateCourse(id, dto));
    }

    @ApiOperation("发布课程")
    @PutMapping("/{id}/publish")
    public R<Void> publish(@PathVariable("id") Long id) {
        courseService.publish(id);
        return R.ok();
    }

    @ApiOperation("下架课程")
    @PutMapping("/{id}/unpublish")
    public R<Boolean> unpublish(@PathVariable("id") Long id) {
        return R.ok(courseService.unpublish(id));
    }

    @ApiOperation("删除课程")
    @DeleteMapping("/{id}")
    public R<Boolean> deleteCourse(@PathVariable("id") Long id) {
        return R.ok(courseService.deleteCourse(id));
    }

    @ApiOperation("课程小节数量")
    @GetMapping("/{id}/section-count")
    public R<Integer> sectionCount(@PathVariable("id") Long id) {
        return R.ok(courseService.countSections(id));
    }

    /** 批量查询课程简要信息，供课表服务回填课程名称与封面。 */
    @ApiOperation("批量查询课程简版信息")
    @GetMapping("/simple/list")
    public R<List<CourseSimpleDTO>> simpleList(@RequestParam("ids") List<Long> ids) {
        return R.ok(courseService.listSimple(ids));
    }

    /** 搜索服务内部调用：获取指定企业下所有已发布课程的索引文档。 */
    @ApiOperation("查询搜索文档（内部调用）")
    @GetMapping("/search-documents")
    public R<List<CourseSearchDocDTO>> searchDocuments(@RequestParam("tenantId") Long tenantId) {
        return R.ok(courseService.searchDocuments(tenantId));
    }
}
