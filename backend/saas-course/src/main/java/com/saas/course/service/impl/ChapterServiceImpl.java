package com.saas.course.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.saas.common.exception.BizException;
import com.saas.common.utils.TenantContext;
import com.saas.course.domain.dto.ChapterFormDTO;
import com.saas.course.domain.po.Chapter;
import com.saas.course.domain.po.Section;
import com.saas.course.domain.vo.ChapterVO;
import com.saas.course.domain.vo.SectionVO;
import com.saas.course.mapper.ChapterMapper;
import com.saas.course.service.IChapterService;
import com.saas.course.service.ISectionService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 章节业务实现。
 * <p>章节归属于课程，下面挂小节。章节下仍有小节时不允许删除。</p>
 */
@Service
@RequiredArgsConstructor
public class ChapterServiceImpl extends ServiceImpl<ChapterMapper, Chapter> implements IChapterService {

    /** 排序默认值 */
    private static final int DEFAULT_SORT = 0;

    private final ISectionService sectionService;

    @Override
    public Long createChapter(ChapterFormDTO dto) {
        Long tenantId = TenantContext.getTenant();
        if (tenantId == null || tenantId == 0) {
            throw new BizException("缺少企业上下文");
        }
        Chapter chapter = new Chapter()
                .setTenantId(tenantId)
                .setCourseId(dto.getCourseId())
                .setName(dto.getName())
                .setSort(dto.getSort() == null ? nextSort(dto.getCourseId()) : dto.getSort());
        save(chapter);
        return chapter.getId();
    }

    /** 计算课程内章节的下一个排序值。 */
    private int nextSort(Long courseId) {
        Chapter last = lambdaQuery()
                .eq(Chapter::getCourseId, courseId)
                .orderByDesc(Chapter::getSort)
                .last("limit 1")
                .one();
        if (last == null || last.getSort() == null) {
            return 1;
        }
        return last.getSort() + 1;
    }

    /**
     * 查询课程下的全部章节（按排序值升序），每个章节附带其小节列表。
     */
    @Override
    public List<ChapterVO> listByCourse(Long courseId) {
        List<Chapter> chapters = lambdaQuery()
                .eq(Chapter::getCourseId, courseId)
                .orderByAsc(Chapter::getSort)
                .list();

        List<ChapterVO> result = new ArrayList<>();
        for (Chapter chapter : chapters) {
            ChapterVO vo = new ChapterVO();
            BeanUtils.copyProperties(chapter, vo);
            List<SectionVO> sections = sectionService.listByChapter(chapter.getId());
            vo.setSections(sections);
            result.add(vo);
        }
        return result;
    }

    @Override
    public boolean updateChapter(Long id, ChapterFormDTO dto) {
        Chapter chapter = requireChapter(id);
        chapter.setName(dto.getName());
        if (dto.getSort() != null) {
            chapter.setSort(dto.getSort());
        }
        return updateById(chapter);
    }

    @Override
    public boolean deleteChapter(Long id) {
        requireChapter(id);
        long sectionCount = sectionService.lambdaQuery()
                .eq(Section::getChapterId, id)
                .count();
        if (sectionCount > 0) {
            throw new BizException("章节下仍有小节，不能删除");
        }
        return removeById(id);
    }

    private Chapter requireChapter(Long id) {
        Chapter chapter = getById(id);
        if (chapter == null) {
            throw new BizException("章节不存在");
        }
        return chapter;
    }

    /** 排序值为空时使用默认值。 */
    private int sortOrDefault(Integer sort) {
        return sort == null ? DEFAULT_SORT : sort;
    }
}
