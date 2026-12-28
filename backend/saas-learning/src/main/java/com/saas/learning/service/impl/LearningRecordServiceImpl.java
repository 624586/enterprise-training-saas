package com.saas.learning.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.saas.api.client.CourseClient;
import com.saas.api.dto.learning.FinishSectionDTO;
import com.saas.api.dto.stat.CourseLearningStatDTO;
import com.saas.api.dto.stat.EmployeeLearningStatDTO;
import com.saas.api.dto.stat.LearningStatDTO;
import com.saas.common.domain.R;
import com.saas.common.exception.BizException;
import com.saas.common.utils.TenantContext;
import com.saas.common.utils.UserContext;
import com.saas.learning.domain.dto.LearningRecordFormDTO;
import com.saas.learning.domain.po.LearningRecord;
import com.saas.learning.domain.po.Lesson;
import com.saas.learning.domain.vo.LearningRecordVO;
import com.saas.learning.mapper.LearningRecordMapper;
import com.saas.learning.service.ILearningRecordService;
import com.saas.learning.service.ILessonService;
import com.saas.learning.service.IPointsService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.Objects;

/**
 * 学习记录业务实现。
 * <p>学习记录按「课表 + 小节」唯一：首次标记完成时更新课表进度；整条课表项完成后发放 1 分。</p>
 */
@Service
@RequiredArgsConstructor
public class LearningRecordServiceImpl extends ServiceImpl<LearningRecordMapper, LearningRecord>
        implements ILearningRecordService {

    /** 课表状态：0未开始 1学习中 2已完成 3已过期 */
    private static final int STATUS_IN_PROGRESS = 1;
    private static final int STATUS_COMPLETED = 2;
    private static final int STATUS_OVERDUE = 3;

    private final ILessonService lessonService;
    private final IPointsService pointsService;
    private final CourseClient courseClient;

    @Override
    @Transactional
    public void report(LearningRecordFormDTO dto) {
        Long employeeId = UserContext.getUser();
        if (employeeId == null) {
            throw new BizException(401, "请先登录");
        }
        reportForUser(dto, employeeId);
    }

    @Override
    @Transactional
    public void finishSection(FinishSectionDTO dto) {
        if (dto.getEmployeeId() == null || dto.getCourseId() == null || dto.getSectionId() == null) {
            return;
        }
        Long previous = TenantContext.getTenant();
        boolean switched = dto.getTenantId() != null && !Objects.equals(previous, dto.getTenantId());
        if (switched) {
            TenantContext.setTenant(dto.getTenantId());
        }
        try {
            Lesson lesson = lessonService.lambdaQuery()
                    .eq(Lesson::getEmployeeId, dto.getEmployeeId())
                    .eq(Lesson::getCourseId, dto.getCourseId())
                    .one();
            if (lesson == null) {
                return;
            }
            LearningRecordFormDTO form = new LearningRecordFormDTO();
            form.setLessonId(lesson.getId());
            form.setSectionId(dto.getSectionId());
            form.setMoment(0);
            form.setDuration(dto.getDuration() == null ? 0 : dto.getDuration());
            form.setFinished(true);
            reportForUser(form, dto.getEmployeeId());
        } finally {
            if (switched) {
                if (previous == null) {
                    TenantContext.removeTenant();
                } else {
                    TenantContext.setTenant(previous);
                }
            }
        }
    }

    /** 以指定员工身份写入学习记录。 */
    private void reportForUser(LearningRecordFormDTO dto, Long employeeId) {

        LearningRecord record = lambdaQuery()
                .eq(LearningRecord::getLessonId, dto.getLessonId())
                .eq(LearningRecord::getSectionId, dto.getSectionId())
                .one();

        // 只有“本次上报使小节从未完成变为完成”时，才算首次完成
        boolean newlyFinished;
        if (record == null) {
            newlyFinished = createRecord(dto, employeeId);
        } else {
            newlyFinished = updateRecord(record, dto);
        }

        if (newlyFinished) {
            onFirstFinished(dto, employeeId);
        }
    }

    /**
     * 新建学习记录。
     *
     * @return 本次是否为首次完成
     */
    private boolean createRecord(LearningRecordFormDTO dto, Long employeeId) {
        boolean finished = Boolean.TRUE.equals(dto.getFinished());
        LearningRecord record = new LearningRecord()
                .setLessonId(dto.getLessonId())
                .setEmployeeId(employeeId)
                .setSectionId(dto.getSectionId())
                .setMoment(dto.getMoment() == null ? 0 : dto.getMoment())
                .setDuration(dto.getDuration() == null ? 0 : dto.getDuration())
                .setFinished(finished);
        if (finished) {
            record.setFinishTime(LocalDateTime.now());
        }
        save(record);
        return finished;
    }

    /**
     * 更新已有学习记录。未提交的字段保持原值，已完成的小节不会被“重新完成”。
     *
     * @return 本次是否为首次完成
     */
    private boolean updateRecord(LearningRecord record, LearningRecordFormDTO dto) {
        boolean wasFinished = Boolean.TRUE.equals(record.getFinished());
        if (dto.getMoment() != null) {
            record.setMoment(dto.getMoment());
        }
        if (dto.getDuration() != null) {
            record.setDuration(dto.getDuration());
        }

        boolean newlyFinished = false;
        if (Boolean.TRUE.equals(dto.getFinished()) && !wasFinished) {
            record.setFinished(true);
            record.setFinishTime(LocalDateTime.now());
            newlyFinished = true;
        }
        updateById(record);
        return newlyFinished;
    }

    /**
     * 查询课程小节总数。
     * <p>课程服务不可用时返回 0，宁可保持“学习中”也不误判为完成。</p>
     */
    private int resolveSectionCount(Long courseId) {
        try {
            R<Integer> result = courseClient.sectionCount(courseId);
            if (result != null && result.getCode() == 200 && result.getData() != null) {
                return result.getData();
            }
        } catch (Exception ignored) {
            // 课程服务异常时不误判完成
        }
        return 0;
    }

    /**
     * 首次完成小节后的副作用：更新课表进度；全部小节完成时为该课表项加 1 分。
     * 课表不存在时直接返回，不加分。
     */
    private void onFirstFinished(LearningRecordFormDTO dto, Long employeeId) {
        Lesson lesson = lessonService.getById(dto.getLessonId());
        if (lesson == null) {
            return;
        }

        int totalSections = resolveSectionCount(lesson.getCourseId());
        LocalDateTime learnedAt = LocalDateTime.now();
        if (lessonService.advanceProgress(lesson.getId(), dto.getSectionId(), totalSections, learnedAt) <= 0) {
            return;
        }
        Lesson updatedLesson = lessonService.getById(lesson.getId());

        // 完整完成一条学习任务计 1 分。唯一来源为课表项 ID，避免重复完成或并发请求重复入账。
        Long tenantId = TenantContext.getTenant();
        if (updatedLesson != null && Objects.equals(updatedLesson.getStatus(), STATUS_COMPLETED)
                && tenantId != null && tenantId != 0) {
            pointsService.addLessonCompletionPoints(tenantId, employeeId, lesson.getId());
        }
    }

    @Override
    public LearningStatDTO stats(Long tenantId, Integer recentDays) {
        Long statTenantId = tenantId == null ? TenantContext.getTenant() : tenantId;
        if (statTenantId == null || statTenantId == 0) {
            throw new BizException("缺少企业上下文");
        }
        int days = recentDays == null || recentDays < 1 ? 7 : Math.min(recentDays, 365);

        // 统计指定企业的数据时临时切换租户上下文，结束后必须还原
        Long previousTenant = TenantContext.getTenant();
        boolean switched = !Objects.equals(previousTenant, statTenantId);
        if (switched) {
            TenantContext.setTenant(statTenantId);
        }
        try {
            return buildStat(statTenantId, days);
        } finally {
            restoreTenant(switched, previousTenant);
        }
    }

    /** 还原切换前的租户上下文：切换前无租户则清空，否则恢复原值。 */
    private void restoreTenant(boolean switched, Long previousTenant) {
        if (!switched) {
            return;
        }
        if (previousTenant == null) {
            TenantContext.removeTenant();
        } else {
            TenantContext.setTenant(previousTenant);
        }
    }

    /** 汇总指定企业的学习统计（整体、按课程、按员工）。调用前需已切换到该企业的租户上下文。 */
    private LearningStatDTO buildStat(Long statTenantId, int days) {
        List<Lesson> lessons = lessonService.lambdaQuery()
                .eq(Lesson::getTenantId, statTenantId)
                .list();

        LearningStatDTO stat = new LearningStatDTO();
        stat.setTotalAssignments((long) lessons.size());
        stat.setCompletedAssignments(countByStatus(lessons, STATUS_COMPLETED));
        stat.setInProgressAssignments(countByStatus(lessons, STATUS_IN_PROGRESS));
        stat.setOverdueAssignments(countByStatus(lessons, STATUS_OVERDUE));
        stat.setActiveLearners(baseMapper.countActiveEmployees(statTenantId,
                LocalDateTime.now().minusDays(days)));
        stat.setTotalLearningDuration(baseMapper.sumLearningDuration(statTenantId));
        stat.setCourses(buildCourseStats(lessons));
        stat.setEmployees(buildEmployeeStats(lessons));
        return stat;
    }

    /** 按课程分组统计，分组顺序与课表首次出现顺序一致。 */
    private List<CourseLearningStatDTO> buildCourseStats(List<Lesson> lessons) {
        Map<Long, List<Lesson>> groups = groupBy(lessons, Lesson::getCourseId);
        List<CourseLearningStatDTO> result = new ArrayList<>();
        for (Map.Entry<Long, List<Lesson>> entry : groups.entrySet()) {
            List<Lesson> group = entry.getValue();
            long assignedCount = group.size();
            long completedCount = countByStatus(group, STATUS_COMPLETED);

            CourseLearningStatDTO dto = new CourseLearningStatDTO();
            dto.setCourseId(entry.getKey());
            dto.setAssignedCount(assignedCount);
            dto.setCompletedCount(completedCount);
            dto.setInProgressCount(countByStatus(group, STATUS_IN_PROGRESS));
            dto.setOverdueCount(countByStatus(group, STATUS_OVERDUE));
            dto.setCompletionRate(rate(completedCount, assignedCount));
            result.add(dto);
        }
        return result;
    }

    /** 按员工分组统计，最后学习时间取该员工所有课表中的最大值。 */
    private List<EmployeeLearningStatDTO> buildEmployeeStats(List<Lesson> lessons) {
        Map<Long, List<Lesson>> groups = groupBy(lessons, Lesson::getEmployeeId);
        List<EmployeeLearningStatDTO> result = new ArrayList<>();
        for (Map.Entry<Long, List<Lesson>> entry : groups.entrySet()) {
            List<Lesson> group = entry.getValue();
            long assignedCount = group.size();
            long completedCount = countByStatus(group, STATUS_COMPLETED);

            EmployeeLearningStatDTO dto = new EmployeeLearningStatDTO();
            dto.setEmployeeId(entry.getKey());
            dto.setAssignedCount(assignedCount);
            dto.setCompletedCount(completedCount);
            dto.setInProgressCount(countByStatus(group, STATUS_IN_PROGRESS));
            dto.setCompletionRate(rate(completedCount, assignedCount));
            dto.setLastLearnTime(latestLearnTime(group));
            result.add(dto);
        }
        return result;
    }

    /** 统计某个状态的课表数量。 */
    private long countByStatus(List<Lesson> lessons, int status) {
        long count = 0;
        for (Lesson lesson : lessons) {
            if (Objects.equals(lesson.getStatus(), status)) {
                count++;
            }
        }
        return count;
    }

    /** 取一组课表中最晚的学习时间，没有任何学习记录时返回 null。 */
    private LocalDateTime latestLearnTime(List<Lesson> lessons) {
        LocalDateTime latest = null;
        for (Lesson lesson : lessons) {
            LocalDateTime time = lesson.getLatestLearnTime();
            if (time != null && (latest == null || time.isAfter(latest))) {
                latest = time;
            }
        }
        return latest;
    }

    /** 按 key 分组，使用 LinkedHashMap 保证分组顺序稳定。 */
    private <K> Map<K, List<Lesson>> groupBy(List<Lesson> lessons, Function<Lesson, K> keyGetter) {
        Map<K, List<Lesson>> groups = new LinkedHashMap<>();
        for (Lesson lesson : lessons) {
            groups.computeIfAbsent(keyGetter.apply(lesson), k -> new ArrayList<>()).add(lesson);
        }
        return groups;
    }

    /** 计算完成率（百分比，保留两位小数）；总数为 0 时返回 0。 */
    private double rate(long completed, long total) {
        if (total == 0) {
            return 0D;
        }
        return Math.round(completed * 10000D / total) / 100D;
    }

    @Override
    public List<LearningRecordVO> listByLesson(Long lessonId) {
        List<LearningRecord> records = lambdaQuery()
                .eq(LearningRecord::getLessonId, lessonId)
                .list();

        List<LearningRecordVO> result = new ArrayList<>();
        for (LearningRecord record : records) {
            LearningRecordVO vo = new LearningRecordVO();
            BeanUtils.copyProperties(record, vo);
            result.add(vo);
        }
        return result;
    }
}
