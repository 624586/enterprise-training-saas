package com.saas.api.client;

import com.saas.api.dto.learning.AssignLessonDTO;
import com.saas.api.dto.learning.FinishSectionDTO;
import com.saas.api.dto.stat.LearningStatDTO;
import com.saas.common.domain.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 学习服务 Feign 客户端，调用 saas-learning-service。
 */
@FeignClient(contextId = "learning", value = "saas-learning-service")
public interface LearningClient {

    /** 指派学习：推送任务为员工创建课表时调用。 */
    @PostMapping("/lessons/assign")
    R<Long> assign(@RequestBody AssignLessonDTO dto);

    /** 标记考试小节完成，供考试提交后调用。 */
    @PostMapping("/learning-records/internal/finish")
    R<Void> finishSection(@RequestBody FinishSectionDTO dto);

    /** 企业学习统计。 */
    @GetMapping("/learning-records/stats")
    R<LearningStatDTO> stats(@RequestParam("tenantId") Long tenantId,
                             @RequestParam(value = "recentDays", required = false) Integer recentDays);
}
