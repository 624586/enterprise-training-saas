package com.saas.data.service.impl;

import com.saas.api.client.CourseClient;
import com.saas.api.client.ExamStatClient;
import com.saas.api.client.LearningClient;
import com.saas.api.client.MemberClient;
import com.saas.api.client.PointsClient;
import com.saas.api.dto.course.CourseSimpleDTO;
import com.saas.api.dto.stat.CourseLearningStatDTO;
import com.saas.api.dto.stat.DepartmentMemberStatDTO;
import com.saas.api.dto.stat.EmployeeLearningStatDTO;
import com.saas.api.dto.stat.ExamStatDTO;
import com.saas.api.dto.stat.LearningStatDTO;
import com.saas.api.dto.stat.MemberSimpleDTO;
import com.saas.api.dto.stat.MemberStatDTO;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.exception.BizException;
import com.saas.common.utils.TenantContext;
import com.saas.data.domain.vo.CompletionReportVO;
import com.saas.data.domain.vo.CourseCompletionVO;
import com.saas.data.domain.vo.DepartmentCompletionVO;
import com.saas.data.domain.vo.EmployeeProgressVO;
import com.saas.data.domain.vo.TenantDashboardVO;
import com.saas.data.service.IDataStatService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 企业数据统计业务实现。
 * <p>数据来自成员、学习、考试、课程四个服务的统计接口，本类只负责组装与计算比率，
 * 不直接访问数据库。</p>
 */
@Service
@RequiredArgsConstructor
public class DataStatServiceImpl implements IDataStatService {

    /** 默认统计最近 7 天的活跃情况 */
    private static final int DEFAULT_RECENT_DAYS = 7;
    /** 最长统计范围：365 天 */
    private static final int MAX_RECENT_DAYS = 365;
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 200;

    private final MemberClient memberClient;
    private final LearningClient learningClient;
    private final ExamStatClient examStatClient;
    private final CourseClient courseClient;
    private final PointsClient pointsClient;

    // ==================== 看板与报表 ====================

    @Override
    public TenantDashboardVO dashboard(Integer recentDays) {
        Long tenantId = requireTenant();
        int days = normalizeRecentDays(recentDays);
        MemberStatDTO memberStat = memberStats(tenantId);
        LearningStatDTO learningStat = learningStats(tenantId, days);
        ExamStatDTO examStat = examStats(tenantId, null);

        TenantDashboardVO vo = new TenantDashboardVO();
        vo.setTotalMembers(memberStat.getTotalMembers());
        vo.setActiveMembers(learningStat.getActiveLearners());
        vo.setTotalAssignments(learningStat.getTotalAssignments());
        vo.setCompletedAssignments(learningStat.getCompletedAssignments());
        vo.setInProgressAssignments(learningStat.getInProgressAssignments());
        vo.setOverdueAssignments(learningStat.getOverdueAssignments());
        vo.setCompletionRate(rate(learningStat.getCompletedAssignments(), learningStat.getTotalAssignments()));
        vo.setTotalLearningDuration(learningStat.getTotalLearningDuration());
        vo.setExamRecords(examStat.getTotalRecords());
        vo.setExamParticipants(examStat.getParticipantCount());
        vo.setExamPassRate(examStat.getPassRate());
        vo.setExamAverageScore(examStat.getAverageScore());
        vo.setExamCorrectRate(examStat.getCorrectRate());
        vo.setTotalPoints(tenantTotalPoints(tenantId));
        vo.setCourseCompletion(buildCourseCompletion(learningStat));
        vo.setDepartmentCompletion(buildDepartmentCompletion(memberStat, learningStat, days));
        return vo;
    }

    @Override
    public CompletionReportVO completionReport(Integer recentDays) {
        Long tenantId = requireTenant();
        int days = normalizeRecentDays(recentDays);
        MemberStatDTO memberStat = memberStats(tenantId);
        LearningStatDTO learningStat = learningStats(tenantId, days);

        CompletionReportVO vo = new CompletionReportVO();
        vo.setTotalAssignments(learningStat.getTotalAssignments());
        vo.setCompletedAssignments(learningStat.getCompletedAssignments());
        vo.setInProgressAssignments(learningStat.getInProgressAssignments());
        vo.setOverdueAssignments(learningStat.getOverdueAssignments());
        vo.setCompletionRate(rate(learningStat.getCompletedAssignments(), learningStat.getTotalAssignments()));
        vo.setByCourse(buildCourseCompletion(learningStat));
        vo.setByDepartment(buildDepartmentCompletion(memberStat, learningStat, days));
        return vo;
    }

    @Override
    public ExamStatDTO examReport(Long examId) {
        return examStats(requireTenant(), examId);
    }

    /** 积分服务不可用时看板其他统计仍可展示。 */
    private Long tenantTotalPoints(Long tenantId) {
        try {
            R<Long> result = pointsClient.tenantTotal(tenantId);
            if (result != null && result.getCode() == 200 && result.getData() != null) {
                return result.getData();
            }
        } catch (Exception ignored) {
            // 积分汇总失败不影响学习数据看板
        }
        return null;
    }

    // ==================== 员工进度 ====================

    /**
     * 员工学习进度分页。
     * 排序规则：完课率从低到高（没有学习记录的排最前），完课率相同时按用户 ID 升序。
     */
    @Override
    public PageDTO<EmployeeProgressVO> employeeProgress(Long departmentId, Integer pageNo, Integer pageSize) {
        Long tenantId = requireTenant();
        MemberStatDTO memberStat = memberStats(tenantId);
        LearningStatDTO learningStat = learningStats(tenantId, DEFAULT_RECENT_DAYS);
        Map<Long, EmployeeLearningStatDTO> learningByEmployee = indexEmployeeStats(learningStat);

        List<EmployeeProgressVO> all = new ArrayList<>();
        for (MemberSimpleDTO member : memberStat.getMembers()) {
            if (departmentId != null && !Objects.equals(departmentId, member.getDepartmentId())) {
                continue;
            }
            all.add(toEmployeeProgress(member, learningByEmployee.get(member.getUserId())));
        }
        all.sort(Comparator.comparing(EmployeeProgressVO::getCompletionRate,
                        Comparator.nullsFirst(Double::compareTo))
                .thenComparing(EmployeeProgressVO::getUserId));

        return paginate(all, pageNo, pageSize);
    }

    /** 按页截取员工列表；页码越界时返回空列表，总页数向上取整。 */
    private PageDTO<EmployeeProgressVO> paginate(List<EmployeeProgressVO> all, Integer pageNo, Integer pageSize) {
        int currentPage = pageNo == null || pageNo < 1 ? 1 : pageNo;
        int size = pageSize == null || pageSize < 1 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int from = Math.min((currentPage - 1) * size, all.size());
        int to = Math.min(from + size, all.size());
        long pages = all.isEmpty() ? 0L : (all.size() + size - 1L) / size;
        return new PageDTO<>((long) all.size(), pages, new ArrayList<>(all.subList(from, to)));
    }

    /**
     * 以员工 ID 建立索引。重复 ID 直接抛异常，暴露数据异常而不是静默覆盖。
     * 员工进度列表使用此严格版本。
     */
    private Map<Long, EmployeeLearningStatDTO> indexEmployeeStats(LearningStatDTO learningStat) {
        Map<Long, EmployeeLearningStatDTO> index = new HashMap<>();
        for (EmployeeLearningStatDTO item : learningStat.getEmployees()) {
            if (index.put(item.getEmployeeId(), item) != null) {
                throw new IllegalStateException("员工学习统计存在重复记录：" + item.getEmployeeId());
            }
        }
        return index;
    }

    /**
     * 以员工 ID 建立索引，重复 ID 保留第一条。
     * 部门汇总使用此宽松版本，与原实现保持一致。
     */
    private Map<Long, EmployeeLearningStatDTO> indexEmployeeStatsKeepFirst(LearningStatDTO learningStat) {
        Map<Long, EmployeeLearningStatDTO> index = new HashMap<>();
        for (EmployeeLearningStatDTO item : learningStat.getEmployees()) {
            index.putIfAbsent(item.getEmployeeId(), item);
        }
        return index;
    }

    private EmployeeProgressVO toEmployeeProgress(MemberSimpleDTO member, EmployeeLearningStatDTO learning) {
        EmployeeProgressVO vo = new EmployeeProgressVO();
        vo.setUserId(member.getUserId());
        vo.setName(member.getName());
        vo.setDepartmentId(member.getDepartmentId());
        vo.setDepartmentName(member.getDepartmentName());
        // 没有学习记录的员工，各项统计按 0 展示
        vo.setAssignedCount(learning == null ? 0L : learning.getAssignedCount());
        vo.setCompletedCount(learning == null ? 0L : learning.getCompletedCount());
        vo.setInProgressCount(learning == null ? 0L : learning.getInProgressCount());
        vo.setCompletionRate(learning == null ? 0D : learning.getCompletionRate());
        vo.setLastLearnTime(learning == null ? null : learning.getLastLearnTime());
        return vo;
    }

    // ==================== 课程与部门汇总 ====================

    /** 按课程汇总完课情况，课程名称通过课程服务回填；查不到名称时显示“课程-ID”。 */
    private List<CourseCompletionVO> buildCourseCompletion(LearningStatDTO learningStat) {
        List<CourseCompletionVO> result = new ArrayList<>();
        if (CollectionUtils.isEmpty(learningStat.getCourses())) {
            return result;
        }
        Map<Long, String> courseNames = loadCourseNames(learningStat.getCourses());
        for (CourseLearningStatDTO item : learningStat.getCourses()) {
            CourseCompletionVO vo = new CourseCompletionVO();
            vo.setCourseId(item.getCourseId());
            vo.setCourseName(courseNames.getOrDefault(item.getCourseId(), "课程-" + item.getCourseId()));
            vo.setAssignedCount(item.getAssignedCount());
            vo.setCompletedCount(item.getCompletedCount());
            vo.setCompletionRate(item.getCompletionRate());
            result.add(vo);
        }
        return result;
    }

    /** 批量查询课程名称。课程服务失败时返回空 Map，统计仍可展示（名称用占位符）。 */
    private Map<Long, String> loadCourseNames(List<CourseLearningStatDTO> courses) {
        Map<Long, String> courseNames = new HashMap<>();
        List<Long> courseIds = new ArrayList<>();
        for (CourseLearningStatDTO course : courses) {
            if (course.getCourseId() != null) {
                courseIds.add(course.getCourseId());
            }
        }
        if (courseIds.isEmpty()) {
            return courseNames;
        }
        R<List<CourseSimpleDTO>> result = courseClient.getSimpleList(courseIds);
        if (result == null || result.getCode() != 200 || result.getData() == null) {
            return courseNames;
        }
        for (CourseSimpleDTO course : result.getData()) {
            // 同一课程出现多次时保留第一条
            courseNames.putIfAbsent(course.getId(), course.getName());
        }
        return courseNames;
    }

    /**
     * 按部门汇总学习情况：先按部门归集成员的用户 ID，再累加每位成员的指派数与完成数。
     * 活跃人数统计最近 recentDays 天内有学习记录的成员。
     */
    private List<DepartmentCompletionVO> buildDepartmentCompletion(MemberStatDTO memberStat,
                                                                   LearningStatDTO learningStat,
                                                                   int recentDays) {
        List<DepartmentCompletionVO> result = new ArrayList<>();
        if (CollectionUtils.isEmpty(memberStat.getDepartments())) {
            return result;
        }
        Map<Long, List<Long>> userIdsByDepartment = groupUserIdsByDepartment(memberStat.getMembers());
        Map<Long, EmployeeLearningStatDTO> learningByEmployee = indexEmployeeStatsKeepFirst(learningStat);
        LocalDateTime since = LocalDateTime.now().minusDays(recentDays);

        for (DepartmentMemberStatDTO department : memberStat.getDepartments()) {
            List<Long> userIds = userIdsByDepartment.getOrDefault(department.getDepartmentId(), new ArrayList<>());
            long assigned = 0L;
            long completed = 0L;
            long active = 0L;
            for (Long userId : userIds) {
                EmployeeLearningStatDTO learning = learningByEmployee.get(userId);
                if (learning == null) {
                    continue;
                }
                assigned += valueOrZero(learning.getAssignedCount());
                completed += valueOrZero(learning.getCompletedCount());
                if (isActiveSince(learning.getLastLearnTime(), since)) {
                    active++;
                }
            }

            DepartmentCompletionVO vo = new DepartmentCompletionVO();
            vo.setDepartmentId(department.getDepartmentId());
            vo.setDepartmentName(department.getDepartmentName());
            vo.setTotalMembers(department.getMemberCount());
            vo.setActiveMembers(active);
            vo.setAssignedCount(assigned);
            vo.setCompletedCount(completed);
            vo.setCompletionRate(rate(completed, assigned));
            result.add(vo);
        }
        return result;
    }

    private Map<Long, List<Long>> groupUserIdsByDepartment(List<MemberSimpleDTO> members) {
        Map<Long, List<Long>> userIdsByDepartment = new HashMap<>();
        for (MemberSimpleDTO member : members) {
            userIdsByDepartment.computeIfAbsent(member.getDepartmentId(), key -> new ArrayList<>())
                    .add(member.getUserId());
        }
        return userIdsByDepartment;
    }

    private boolean isActiveSince(LocalDateTime lastLearnTime, LocalDateTime since) {
        return lastLearnTime != null && !lastLearnTime.isBefore(since);
    }

    // ==================== 远程数据获取 ====================

    private MemberStatDTO memberStats(Long tenantId) {
        return requiredData(memberClient.stats(tenantId), "获取成员统计失败");
    }

    private LearningStatDTO learningStats(Long tenantId, int recentDays) {
        return requiredData(learningClient.stats(tenantId, recentDays), "获取学习统计失败");
    }

    private ExamStatDTO examStats(Long tenantId, Long examId) {
        return requiredData(examStatClient.stats(tenantId, examId), "获取考试统计失败");
    }

    /** 从远程响应中取出数据，响应失败或数据为空时抛出业务异常。 */
    private <T> T requiredData(R<T> result, String message) {
        if (result == null || result.getCode() != 200 || result.getData() == null) {
            throw new BizException(message);
        }
        return result.getData();
    }

    // ==================== 工具方法 ====================

    private Long requireTenant() {
        Long tenantId = TenantContext.getTenant();
        if (tenantId == null || tenantId == 0) {
            throw new BizException("缺少企业上下文");
        }
        return tenantId;
    }

    /** 统计天数：未指定或小于 1 时用默认值，最大 365 天。 */
    private int normalizeRecentDays(Integer recentDays) {
        if (recentDays == null || recentDays < 1) {
            return DEFAULT_RECENT_DAYS;
        }
        return Math.min(recentDays, MAX_RECENT_DAYS);
    }

    private long valueOrZero(Long value) {
        return value == null ? 0L : value;
    }

    /** 完成率（百分比，保留两位小数）；Long 参数为空时按 0 处理，分母为 0 返回 0。 */
    private double rate(Long numerator, Long denominator) {
        return rate(valueOrZero(numerator), valueOrZero(denominator));
    }

    private double rate(long numerator, long denominator) {
        if (denominator <= 0) {
            return 0D;
        }
        return Math.round(numerator * 10000D / denominator) / 100D;
    }
}
