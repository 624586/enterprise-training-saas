package com.saas.learning.controller;

import com.saas.api.dto.stat.LearningStatDTO;
import com.saas.common.domain.R;
import com.saas.api.dto.learning.FinishSectionDTO;
import com.saas.learning.domain.dto.LearningRecordFormDTO;
import com.saas.learning.domain.vo.LearningRecordVO;
import com.saas.learning.service.ILearningRecordService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;

/**
 * 学习记录接口。
 * <p>前缀由网关 StripPrefix 处理，这里不重复写 /ls。</p>
 */
@Api(tags = "学习记录")
@RestController
@RequestMapping("/learning-records")
@RequiredArgsConstructor
public class LearningRecordController {

    private final ILearningRecordService recordService;

    /** 内部接口：考试提交后标记对应小节完成。 */
    @PostMapping("/internal/finish")
    public R<Void> finishSection(@RequestBody FinishSectionDTO dto) {
        recordService.finishSection(dto);
        return R.ok();
    }

    @ApiOperation("上报学习记录")
    @PostMapping
    public R<Void> report(@Valid @RequestBody LearningRecordFormDTO dto) {
        recordService.report(dto);
        return R.ok();
    }

    @ApiOperation("查询某课表的学习记录")
    @GetMapping("/lesson/{lessonId}")
    public R<List<LearningRecordVO>> listByLesson(@PathVariable("lessonId") Long lessonId) {
        return R.ok(recordService.listByLesson(lessonId));
    }

    @ApiOperation("企业学习统计")
    @GetMapping("/stats")
    public R<LearningStatDTO> stats(@RequestParam("tenantId") Long tenantId,
                                    @RequestParam(value = "recentDays", required = false) Integer recentDays) {
        return R.ok(recordService.stats(tenantId, recentDays));
    }
}
