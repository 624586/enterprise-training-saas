package com.saas.course.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.saas.course.domain.dto.SectionFormDTO;
import com.saas.course.domain.po.Section;
import com.saas.course.domain.vo.SectionVO;

import java.util.List;

/**
 * 小节业务接口。
 */
public interface ISectionService extends IService<Section> {

    Long createSection(SectionFormDTO dto);

    List<SectionVO> listByChapter(Long chapterId);

    boolean updateSection(Long id, SectionFormDTO dto);

    boolean deleteSection(Long id);
}
