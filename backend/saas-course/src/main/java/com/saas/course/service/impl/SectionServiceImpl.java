package com.saas.course.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.saas.common.exception.BizException;
import com.saas.common.utils.TenantContext;
import com.saas.course.domain.dto.SectionFormDTO;
import com.saas.course.domain.po.Section;
import com.saas.course.domain.vo.SectionVO;
import com.saas.course.mapper.SectionMapper;
import com.saas.course.service.ISectionService;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 小节业务实现。
 * <p>小节是学习的最小单位，类型默认 1（视频），时长单位为秒。</p>
 */
@Service
public class SectionServiceImpl extends ServiceImpl<SectionMapper, Section> implements ISectionService {

    /** 小节类型默认值：1视频 */
    private static final int DEFAULT_TYPE = 1;
    private static final int DEFAULT_DURATION = 0;
    private static final int DEFAULT_SORT = 0;

    @Override
    public Long createSection(SectionFormDTO dto) {
        Long tenantId = TenantContext.getTenant();
        if (tenantId == null || tenantId == 0) {
            throw new BizException("缺少企业上下文");
        }
        Section section = new Section()
                .setTenantId(tenantId)
                .setCourseId(dto.getCourseId())
                .setChapterId(dto.getChapterId())
                .setName(dto.getName())
                .setType(typeOrDefault(dto.getType()))
                .setVideoUrl(dto.getVideoUrl())
                .setDuration(durationOrDefault(dto.getDuration()))
                .setSort(dto.getSort() == null ? nextSort(dto.getChapterId()) : dto.getSort());
        save(section);
        return section.getId();
    }

    /** 计算章节内小节的下一个排序值。 */
    private int nextSort(Long chapterId) {
        Section last = lambdaQuery()
                .eq(Section::getChapterId, chapterId)
                .orderByDesc(Section::getSort)
                .last("limit 1")
                .one();
        if (last == null || last.getSort() == null) {
            return 1;
        }
        return last.getSort() + 1;
    }

    @Override
    public List<SectionVO> listByChapter(Long chapterId) {
        List<Section> sections = lambdaQuery()
                .eq(Section::getChapterId, chapterId)
                .orderByAsc(Section::getSort)
                .list();

        List<SectionVO> result = new ArrayList<>();
        for (Section section : sections) {
            SectionVO vo = new SectionVO();
            BeanUtils.copyProperties(section, vo);
            result.add(vo);
        }
        return result;
    }

    @Override
    public boolean updateSection(Long id, SectionFormDTO dto) {
        Section section = requireSection(id);
        section.setName(dto.getName())
                .setType(typeOrDefault(dto.getType()))
                .setVideoUrl(dto.getVideoUrl())
                .setDuration(durationOrDefault(dto.getDuration()));
        if (dto.getSort() != null) {
            section.setSort(dto.getSort());
        }
        return updateById(section);
    }

    @Override
    public boolean deleteSection(Long id) {
        requireSection(id);
        return removeById(id);
    }

    private Section requireSection(Long id) {
        Section section = getById(id);
        if (section == null) {
            throw new BizException("小节不存在");
        }
        return section;
    }

    private int typeOrDefault(Integer type) {
        return type == null ? DEFAULT_TYPE : type;
    }

    private int durationOrDefault(Integer duration) {
        return duration == null ? DEFAULT_DURATION : duration;
    }

    private int sortOrDefault(Integer sort) {
        return sort == null ? DEFAULT_SORT : sort;
    }
}
