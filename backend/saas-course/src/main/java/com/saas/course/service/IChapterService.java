package com.saas.course.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.saas.course.domain.dto.ChapterFormDTO;
import com.saas.course.domain.po.Chapter;
import com.saas.course.domain.vo.ChapterVO;

import java.util.List;

/**
 * 章节业务接口。
 */
public interface IChapterService extends IService<Chapter> {

    Long createChapter(ChapterFormDTO dto);

    List<ChapterVO> listByCourse(Long courseId);

    boolean updateChapter(Long id, ChapterFormDTO dto);

    boolean deleteChapter(Long id);
}
