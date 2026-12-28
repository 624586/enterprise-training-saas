package com.saas.learning.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.saas.learning.domain.po.Lesson;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

/**
 * Lesson Mapper。
 */
public interface LessonMapper extends BaseMapper<Lesson> {

    /** 原子推进课表进度，避免并发完成不同小节时覆盖 learned_sections。 */
    @Update("UPDATE lesson SET "
            + "status = CASE WHEN #{totalSections} > 0 "
            + "AND COALESCE(learned_sections, 0) + 1 >= #{totalSections} THEN 2 ELSE 1 END, "
            + "learned_sections = COALESCE(learned_sections, 0) + 1, "
            + "latest_section_id = #{sectionId}, latest_learn_time = #{learnTime}, update_time = #{learnTime} "
            + "WHERE id = #{lessonId} AND deleted = 0")
    int advanceProgress(@Param("lessonId") Long lessonId,
                        @Param("sectionId") Long sectionId,
                        @Param("totalSections") Integer totalSections,
                        @Param("learnTime") LocalDateTime learnTime);
}
