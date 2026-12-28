package com.saas.api.client;

import com.saas.api.dto.stat.ExamStatDTO;
import com.saas.common.domain.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 考试统计 Feign 客户端，调用 saas-exam-service。
 */
@FeignClient(contextId = "examStat", value = "saas-exam-service")
public interface ExamStatClient {

    /** 企业考试统计，可按考试 ID 过滤。 */
    @GetMapping("/exams/stats")
    R<ExamStatDTO> stats(@RequestParam("tenantId") Long tenantId,
                         @RequestParam(value = "examId", required = false) Long examId);
}
