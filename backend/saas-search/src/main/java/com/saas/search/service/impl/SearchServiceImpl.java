package com.saas.search.service.impl;

import com.saas.api.client.CourseClient;
import com.saas.api.dto.search.CourseSearchDocDTO;
import com.saas.api.dto.search.SectionSearchDTO;
import com.saas.common.domain.R;
import com.saas.common.exception.BizException;
import com.saas.common.utils.TenantContext;
import com.saas.search.domain.vo.SearchResultVO;
import com.saas.search.service.ISearchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 搜索优先使用 Elasticsearch；未启用或发生故障时回落到本地检索。 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SearchServiceImpl implements ISearchService {

    /** 完全匹配、部分匹配、简介匹配三档分值 */
    private static final int SCORE_EXACT_TITLE = 100;
    private static final int SCORE_PARTIAL_TITLE = 60;
    private static final int SCORE_INTRO = 20;

    private static final int DEFAULT_LIMIT = 20;
    private static final int MAX_LIMIT = 100;

    private final CourseClient courseClient;
    private final ObjectProvider<ElasticsearchCourseSearch> elasticsearchSearchProvider;

    @Override
    public List<SearchResultVO> search(String keyword, Integer limit) {
        if (!StringUtils.hasText(keyword)) {
            throw new BizException("搜索关键字不能为空");
        }
        String normalizedKeyword = keyword.trim().toLowerCase(Locale.ROOT);
        int maxResults = resolveLimit(limit);

        List<CourseSearchDocDTO> courses = loadCourses();
        ElasticsearchCourseSearch elasticsearchSearch = elasticsearchSearchProvider.getIfAvailable();
        Long tenantId = TenantContext.getTenant();
        if (elasticsearchSearch != null && tenantId != null && tenantId != 0) {
            try {
                return elasticsearchSearch.search(tenantId, courses, keyword.trim(), maxResults);
            } catch (Exception e) {
                // 搜索集群或索引暂不可用时，保留原有检索能力，不影响员工查看课程。
                log.warn("Elasticsearch 搜索失败，回落到本地检索：{}", e.getClass().getSimpleName());
            }
        }

        return searchLocally(courses, normalizedKeyword, maxResults);
    }

    private List<SearchResultVO> searchLocally(List<CourseSearchDocDTO> courses,
                                               String normalizedKeyword,
                                               int maxResults) {
        List<SearchResultVO> matches = new ArrayList<>();
        for (CourseSearchDocDTO course : courses) {
            collectCourseMatch(course, normalizedKeyword, matches);
            collectSectionMatches(course, normalizedKeyword, matches);
        }

        // 按分数从高到低排序，截取前 maxResults 条
        matches.sort((left, right) -> Integer.compare(right.getScore(), left.getScore()));
        if (matches.size() > maxResults) {
            return new ArrayList<>(matches.subList(0, maxResults));
        }
        return matches;
    }

    /** 调用课程服务获取当前企业的搜索索引；服务不可用时抛出业务异常。 */
    private List<CourseSearchDocDTO> loadCourses() {
        R<List<CourseSearchDocDTO>> result = courseClient.searchDocuments(TenantContext.getTenant());
        if (result == null || result.getCode() != 200 || result.getData() == null) {
            throw new BizException("获取搜索数据失败");
        }
        return result.getData();
    }

    private int resolveLimit(Integer limit) {
        if (limit == null || limit < 1) {
            return DEFAULT_LIMIT;
        }
        return Math.min(limit, MAX_LIMIT);
    }

    /** 课程本身命中时加入结果（以课程名与简介打分）。 */
    private void collectCourseMatch(CourseSearchDocDTO course, String keyword, List<SearchResultVO> matches) {
        int score = scoreText(course.getCourseName(), course.getIntro(), keyword);
        if (score > 0) {
            matches.add(courseResult(course, score));
        }
    }

    /** 小节命中时加入结果（只以小节名打分）。 */
    private void collectSectionMatches(CourseSearchDocDTO course, String keyword, List<SearchResultVO> matches) {
        if (course.getSections() == null) {
            return;
        }
        for (SectionSearchDTO section : course.getSections()) {
            int score = scoreText(section.getName(), null, keyword);
            if (score > 0) {
                matches.add(sectionResult(course, section, score));
            }
        }
    }

    /**
     * 计算一条记录的相关度。标题完全相等得最高分，标题包含关键字次之，正文包含关键字再次之。
     * 标题与正文可以叠加计分。
     */
    private int scoreText(String title, String content, String keyword) {
        int score = 0;
        if (title != null) {
            String lowerTitle = title.toLowerCase(Locale.ROOT);
            if (lowerTitle.equals(keyword)) {
                score += SCORE_EXACT_TITLE;
            } else if (lowerTitle.contains(keyword)) {
                score += SCORE_PARTIAL_TITLE;
            }
        }
        if (content != null && content.toLowerCase(Locale.ROOT).contains(keyword)) {
            score += SCORE_INTRO;
        }
        return score;
    }

    private SearchResultVO courseResult(CourseSearchDocDTO course, int score) {
        SearchResultVO vo = new SearchResultVO();
        vo.setType("course");
        vo.setCourseId(course.getCourseId());
        vo.setTitle(course.getCourseName());
        vo.setHighlight(course.getIntro());
        vo.setCoverUrl(course.getCoverUrl());
        vo.setScore(score);
        return vo;
    }

    private SearchResultVO sectionResult(CourseSearchDocDTO course, SectionSearchDTO section, int score) {
        SearchResultVO vo = new SearchResultVO();
        vo.setType("section");
        vo.setCourseId(course.getCourseId());
        vo.setSectionId(section.getSectionId());
        vo.setTitle(section.getName());
        vo.setHighlight(course.getCourseName());
        vo.setCoverUrl(course.getCoverUrl());
        vo.setScore(score);
        return vo;
    }
}
