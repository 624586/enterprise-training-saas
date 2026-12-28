package com.saas.learning.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.saas.learning.domain.dto.AssignLessonDTO;
import com.saas.learning.domain.po.Lesson;
import com.saas.learning.domain.vo.LessonVO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 课表业务接口。
 */
public interface ILessonService extends IService<Lesson> {

    /** 指派学习（幂等） */
    Long assign(AssignLessonDTO dto);

    /** 我的课表 */
    List<LessonVO> myLessons();

    /** 课表详情 */
    LessonVO getLessonVO(Long id);

    /** 原子推进完成小节数量，并按总小节数更新课表状态。 */
    int advanceProgress(Long lessonId, Long sectionId, Integer totalSections, LocalDateTime learnTime);
}
