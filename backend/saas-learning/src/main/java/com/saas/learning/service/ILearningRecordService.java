package com.saas.learning.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.saas.api.dto.stat.LearningStatDTO;
import com.saas.api.dto.learning.FinishSectionDTO;
import com.saas.learning.domain.dto.LearningRecordFormDTO;
import com.saas.learning.domain.po.LearningRecord;
import com.saas.learning.domain.vo.LearningRecordVO;

import java.util.List;

/**
 * 学习记录业务接口。
 */
public interface ILearningRecordService extends IService<LearningRecord> {

    /** 上报学习记录 */
    void report(LearningRecordFormDTO dto);

    /** 服务间调用：标记考试小节完成。 */
    void finishSection(FinishSectionDTO dto);

    /** 查询某课表的学习记录 */
    List<LearningRecordVO> listByLesson(Long lessonId);

    /** 企业学习统计 */
    LearningStatDTO stats(Long tenantId, Integer recentDays);
}