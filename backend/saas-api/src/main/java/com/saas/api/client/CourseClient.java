package com.saas.api.client;

import com.saas.api.dto.course.CourseSimpleDTO;
import com.saas.api.dto.search.CourseSearchDocDTO;
import com.saas.common.domain.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * 课程服务 Feign 客户端，调用 saas-course-service。
 */
@FeignClient(contextId = "course", value = "saas-course-service")
public interface CourseClient {

    /** 批量查询课程简要信息，用于课表与统计回填课程名称。 */
    @GetMapping("/courses/simple/list")
    R<List<CourseSimpleDTO>> getSimpleList(@RequestParam("ids") List<Long> ids);

    /** 课程包含的小节总数，用于判断学习是否完成。 */
    @GetMapping("/courses/{id}/section-count")
    R<Integer> sectionCount(@PathVariable("id") Long id);

    /** 查询指定企业下已发布课程的搜索索引文档。 */
    @GetMapping("/courses/search-documents")
    R<List<CourseSearchDocDTO>> searchDocuments(@RequestParam("tenantId") Long tenantId);
}
