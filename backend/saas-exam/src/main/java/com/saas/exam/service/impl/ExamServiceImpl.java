package com.saas.exam.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.saas.api.client.LearningClient;
import com.saas.api.dto.learning.FinishSectionDTO;
import com.saas.api.dto.stat.ExamStatDTO;
import com.saas.api.dto.stat.QuestionAccuracyDTO;
import com.saas.api.dto.stat.ScoreDistributionDTO;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.common.exception.BizException;
import com.saas.common.utils.TenantContext;
import com.saas.common.utils.UserContext;
import com.saas.exam.domain.dto.ExamFormDTO;
import com.saas.exam.domain.dto.SubmitExamDTO;
import com.saas.exam.domain.po.Certificate;
import com.saas.exam.domain.po.Exam;
import com.saas.exam.domain.po.ExamQuestion;
import com.saas.exam.domain.po.ExamRecord;
import com.saas.exam.domain.po.ExamRecordDetail;
import com.saas.exam.domain.po.Question;
import com.saas.exam.domain.po.QuestionDetail;
import com.saas.exam.domain.vo.CertificateVO;
import com.saas.exam.domain.vo.ExamRecordVO;
import com.saas.exam.domain.vo.ExamResultVO;
import com.saas.exam.domain.vo.ExamTakeVO;
import com.saas.exam.domain.vo.QuestionTakeVO;
import com.saas.exam.mapper.CertificateMapper;
import com.saas.exam.mapper.ExamMapper;
import com.saas.exam.mapper.ExamQuestionMapper;
import com.saas.exam.mapper.ExamRecordDetailMapper;
import com.saas.exam.mapper.ExamRecordMapper;
import com.saas.exam.mapper.QuestionDetailMapper;
import com.saas.exam.mapper.QuestionMapper;
import com.saas.exam.service.IExamService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * 考试业务实现。
 * <p>覆盖组卷、答题批阅、成绩统计与证书签发。考试通过后完成对应课表项，积分由学习服务按整项完成发放。</p>
 */
@Service
@RequiredArgsConstructor
public class ExamServiceImpl extends ServiceImpl<ExamMapper, Exam> implements IExamService {

    /** 题型：4 表示判断题 */
    private static final int TYPE_JUDGE = 4;
    /** 考试类型：2 表示正式考试，通过后签发证书 */
    private static final int EXAM_TYPE_FORMAL = 2;
    /** 及格线（百分制） */
    private static final int PASS_SCORE = 60;
    /** 成绩分布的区间数：0-59、60-69、70-79、80-89、90-100 */
    private static final int SCORE_BUCKET_COUNT = 5;

    private final ExamQuestionMapper examQuestionMapper;
    private final QuestionMapper questionMapper;
    private final QuestionDetailMapper questionDetailMapper;
    private final ExamRecordMapper examRecordMapper;
    private final ExamRecordDetailMapper examRecordDetailMapper;
    private final CertificateMapper certificateMapper;
    private final LearningClient learningClient;

    // ==================== 组卷 ====================

    /**
     * 创建试卷。试卷总分为所选题目分值之和，题目顺序按传入顺序保存，作答时按此展示。
     */
    @Override
    @Transactional
    public Long createExam(ExamFormDTO dto) {
        Long tenantId = requireTenant();

        List<Question> questions = questionMapper.selectBatchIds(dto.getQuestionIds());
        if (questions.isEmpty()) {
            throw new BizException("题目不存在");
        }

        // 未设置分值的题按 0 分计入总分
        int totalScore = 0;
        for (Question question : questions) {
            if (question.getScore() != null) {
                totalScore += question.getScore();
            }
        }

        Exam exam = new Exam()
                .setTenantId(tenantId)
                .setCourseId(dto.getCourseId())
                .setSectionId(dto.getSectionId())
                .setName(dto.getName())
                .setType(dto.getType() == null ? 1 : dto.getType())
                .setTotalScore(totalScore)
                .setDuration(dto.getDuration() == null ? 0 : dto.getDuration());
        save(exam);

        // sort 即题目在试卷中的位置，从 0 开始递增
        int sort = 0;
        for (Long questionId : dto.getQuestionIds()) {
            examQuestionMapper.insert(new ExamQuestion()
                    .setTenantId(tenantId)
                    .setExamId(exam.getId())
                    .setQuestionId(questionId)
                    .setSort(sort));
            sort++;
        }
        return exam.getId();
    }

    /** 更新试卷的题目组成、名称和限时，类型与课程小节绑定保持不变。 */
    @Override
    @Transactional
    public boolean updateExam(Long examId, ExamFormDTO dto) {
        Long tenantId = requireTenant();
        Exam exam = getById(examId);
        if (exam == null) {
            throw new BizException("考试不存在");
        }

        List<Long> questionIds = dto.getQuestionIds();
        if (questionIds == null || questionIds.isEmpty()) {
            throw new BizException("考试至少需要一道题目");
        }
        Set<Long> uniqueQuestionIds = new HashSet<>(questionIds);
        if (uniqueQuestionIds.contains(null) || uniqueQuestionIds.size() != questionIds.size()) {
            throw new BizException("题目列表包含无效或重复题目");
        }

        List<Question> questions = questionMapper.selectBatchIds(questionIds);
        if (questions.size() != questionIds.size()) {
            throw new BizException("题目不存在或不属于当前企业");
        }

        int totalScore = 0;
        for (Question question : questions) {
            if (question.getScore() != null) {
                totalScore += question.getScore();
            }
        }

        if (dto.getName() != null && !dto.getName().trim().isEmpty()) {
            exam.setName(dto.getName().trim());
        }
        if (dto.getDuration() != null) {
            if (dto.getDuration() < 0) {
                throw new BizException("考试时长不能小于 0");
            }
            exam.setDuration(dto.getDuration());
        }
        exam.setTotalScore(totalScore);
        updateById(exam);

        // 事务内重建题目关联，sort 保持本次提交的组卷顺序。
        examQuestionMapper.delete(new LambdaQueryWrapper<ExamQuestion>()
                .eq(ExamQuestion::getExamId, examId));
        int sort = 0;
        for (Long questionId : questionIds) {
            examQuestionMapper.insert(new ExamQuestion()
                    .setTenantId(tenantId)
                    .setExamId(examId)
                    .setQuestionId(questionId)
                    .setSort(sort++));
        }
        return true;
    }

    // ==================== 作答 ====================

    /**
     * 获取小节对应的考试题目（不含答案）。
     * 题目按试卷中的顺序组装；题目已被删除时跳过该题。
     */
    @Override
    public ExamTakeVO getExamBySection(Long sectionId) {
        ExamTakeVO takeVO = getExamForAuthoring(sectionId);
        if (takeVO == null) {
            throw new BizException("该小节没有考试");
        }
        if (takeVO.getQuestions().isEmpty()) {
            throw new BizException("考试没有题目");
        }
        return takeVO;
    }

    /** 组卷页读取试卷元数据与题目；未创建试卷时返回空。 */
    @Override
    public ExamTakeVO getExamForAuthoring(Long sectionId) {
        Exam exam = lambdaQuery()
                .eq(Exam::getSectionId, sectionId)
                .orderByDesc(Exam::getCreateTime)
                .last("limit 1")
                .one();
        if (exam == null) {
            return null;
        }

        List<Long> questionIds = loadExamQuestionIds(exam.getId());
        List<Question> questions = questionIds.isEmpty()
                ? Collections.emptyList()
                : questionMapper.selectBatchIds(questionIds);
        Map<Long, Question> questionMap = toMap(questions, Question::getId);
        // 作答页只需要选项，不返回标准答案
        List<QuestionDetail> details = questionIds.isEmpty()
                ? Collections.emptyList()
                : questionDetailMapper.selectBatchIds(questionIds);
        Map<Long, QuestionDetail> detailMap = toMap(details, QuestionDetail::getId);

        List<QuestionTakeVO> questionVOs = new ArrayList<>();
        for (Long questionId : questionIds) {
            Question question = questionMap.get(questionId);
            if (question == null) {
                continue;
            }
            questionVOs.add(toQuestionTakeVO(question, detailMap.get(questionId)));
        }

        ExamTakeVO takeVO = new ExamTakeVO();
        takeVO.setId(exam.getId());
        takeVO.setName(exam.getName());
        takeVO.setType(exam.getType());
        takeVO.setTotalScore(exam.getTotalScore());
        takeVO.setDuration(exam.getDuration());
        takeVO.setQuestionIds(questionIds);
        takeVO.setQuestions(questionVOs);
        return takeVO;
    }

    /** 按试卷中的顺序查询题目 ID 列表。 */
    private List<Long> loadExamQuestionIds(Long examId) {
        List<ExamQuestion> examQuestions = examQuestionMapper.selectList(new LambdaQueryWrapper<ExamQuestion>()
                .eq(ExamQuestion::getExamId, examId)
                .orderByAsc(ExamQuestion::getSort));
        List<Long> questionIds = new ArrayList<>();
        for (ExamQuestion examQuestion : examQuestions) {
            questionIds.add(examQuestion.getQuestionId());
        }
        return questionIds;
    }

    /** 组装作答页题目，detail 为空时选项置空。 */
    private QuestionTakeVO toQuestionTakeVO(Question question, QuestionDetail detail) {
        QuestionTakeVO vo = new QuestionTakeVO();
        vo.setId(question.getId());
        vo.setName(question.getName());
        vo.setType(question.getType());
        vo.setScore(question.getScore());
        vo.setOptions(detail == null ? null : detail.getOptions());
        return vo;
    }

    // ==================== 提交与批阅 ====================

    /**
     * 提交答卷并批阅。流程：先写考试记录（分数待定）→ 逐题判分并写明细 → 回填总分 → 及格则奖励。
     * 整个过程在一个事务内完成；奖励的异常在 {@link #rewardPassedExam} 中已隔离，不会回滚考试。
     */
    @Override
    @Transactional
    public List<ExamResultVO> submit(Long examId, SubmitExamDTO dto) {
        Long employeeId = requireUser();
        Exam exam = getById(examId);
        if (exam == null) {
            throw new BizException("考试不存在");
        }

        List<SubmitExamDTO.Detail> details = dto.getDetails();
        if (details == null) {
            details = Collections.emptyList();
        }
        List<Long> questionIds = new ArrayList<>();
        for (SubmitExamDTO.Detail detail : details) {
            questionIds.add(detail.getQuestionId());
        }

        // 批量加载题目与标准答案，避免逐题查询
        Map<Long, Question> questionMap = new HashMap<>();
        Map<Long, QuestionDetail> detailMap = new HashMap<>();
        if (!questionIds.isEmpty()) {
            questionMap = toMap(questionMapper.selectBatchIds(questionIds), Question::getId);
            detailMap = toMap(questionDetailMapper.selectBatchIds(questionIds), QuestionDetail::getId);
        }

        // 先写入考试记录，分数在批阅完成后回填
        ExamRecord record = new ExamRecord()
                .setTenantId(exam.getTenantId())
                .setExamId(examId)
                .setEmployeeId(employeeId)
                .setTotalScore(exam.getTotalScore())
                .setScore(0)
                .setDuration(dto.getDuration() == null ? 0 : dto.getDuration())
                .setCommitTime(LocalDateTime.now())
                .setStatus(1);
        examRecordMapper.insert(record);

        int totalScore = 0;
        List<ExamResultVO> results = new ArrayList<>();
        for (SubmitExamDTO.Detail submitted : details) {
            Question question = questionMap.get(submitted.getQuestionId());
            QuestionDetail questionDetail = detailMap.get(submitted.getQuestionId());
            // 题目或标准答案缺失时跳过：不计分，也不写明细
            if (question == null || questionDetail == null) {
                continue;
            }

            boolean correct = isCorrect(question.getType(), submitted.getAnswer(), questionDetail.getAnswer());
            int score = 0;
            if (correct && question.getScore() != null) {
                score = question.getScore();
            }
            totalScore += score;

            examRecordDetailMapper.insert(new ExamRecordDetail()
                    .setTenantId(exam.getTenantId())
                    .setExamRecordId(record.getId())
                    .setQuestionId(question.getId())
                    .setAnswer(submitted.getAnswer())
                    .setCorrect(correct)
                    .setScore(score));
            results.add(buildResult(question, questionDetail, submitted.getAnswer(), correct, score));
        }

        record.setScore(totalScore);
        examRecordMapper.updateById(record);

        // 考试小节完成后同步学习进度，失败不影响考试结果
        finishExamSection(exam, employeeId, dto);

        if (isPassed(exam, totalScore)) {
            rewardPassedExam(exam, record);
        }
        return results;
    }

    /** 把考试小节标记为已完成，供课表统计完成进度。 */
    private void finishExamSection(Exam exam, Long employeeId, SubmitExamDTO dto) {
        if (exam.getSectionId() == null || exam.getCourseId() == null) {
            return;
        }
        try {
            FinishSectionDTO finish = new FinishSectionDTO();
            finish.setTenantId(exam.getTenantId());
            finish.setEmployeeId(employeeId);
            finish.setCourseId(exam.getCourseId());
            finish.setSectionId(exam.getSectionId());
            finish.setDuration(dto.getDuration() == null ? 0 : dto.getDuration());
            learningClient.finishSection(finish);
        } catch (Exception ignored) {
            // 学习进度同步失败不影响考试提交结果
        }
    }

    /**
     * 是否及格：得分率不低于 60%。试卷总分为空或不大于 0 时视为未通过。
     */
    private boolean isPassed(Exam exam, int totalScore) {
        if (exam.getTotalScore() == null || exam.getTotalScore() <= 0) {
            return false;
        }
        // 用乘法比较避免浮点误差：totalScore / examTotal >= 60%
        return totalScore * 100 >= exam.getTotalScore() * PASS_SCORE;
    }

    /** 及格后完成对应学习小节；正式考试额外签发证书。 */
    private void rewardPassedExam(Exam exam, ExamRecord record) {
        try {
            if (exam.getType() != null && exam.getType() == EXAM_TYPE_FORMAL) {
                issueCertificate(exam, record);
            }
        } catch (Exception ignored) {
            // 证书签发失败不影响考试结果
        }
    }

    // ==================== 证书 ====================

    @Override
    public List<CertificateVO> myCertificates() {
        Long employeeId = requireUser();
        List<Certificate> certificates = certificateMapper.selectList(new LambdaQueryWrapper<Certificate>()
                .eq(Certificate::getEmployeeId, employeeId)
                .orderByDesc(Certificate::getIssueTime));

        List<CertificateVO> result = new ArrayList<>();
        for (Certificate certificate : certificates) {
            result.add(toCertificateVO(certificate));
        }
        return result;
    }

    /**
     * 查看证书详情。只能查看自己的证书；别人的证书与不存在的证书统一返回“不存在”，避免泄露他人信息。
     */
    @Override
    public CertificateVO certificateDetail(Long id) {
        Long employeeId = requireUser();
        Certificate certificate = certificateMapper.selectById(id);
        if (certificate == null || !employeeId.equals(certificate.getEmployeeId())) {
            throw new BizException("证书不存在");
        }
        return toCertificateVO(certificate);
    }

    /**
     * 签发证书。同一次考试记录只签发一次，已存在则直接返回，防止重复提交时重复发证。
     */
    private void issueCertificate(Exam exam, ExamRecord record) {
        Long existingCount = certificateMapper.selectCount(new LambdaQueryWrapper<Certificate>()
                .eq(Certificate::getExamRecordId, record.getId()));
        if (existingCount != null && existingCount > 0) {
            return;
        }

        Certificate certificate = new Certificate()
                .setTenantId(exam.getTenantId())
                .setEmployeeId(record.getEmployeeId())
                .setExamRecordId(record.getId())
                .setName(exam.getName() + " 合格证书")
                .setIssueTime(LocalDateTime.now());
        certificateMapper.insert(certificate);

        // 证书地址依赖自增 ID，插入后才能生成，因此需要二次更新
        certificate.setUrl("/es/certificates/" + certificate.getId());
        certificateMapper.updateById(certificate);
    }

    private CertificateVO toCertificateVO(Certificate certificate) {
        CertificateVO vo = new CertificateVO();
        vo.setId(certificate.getId());
        vo.setExamRecordId(certificate.getExamRecordId());
        vo.setName(certificate.getName());
        vo.setUrl(certificate.getUrl());
        vo.setIssueTime(certificate.getIssueTime());
        return vo;
    }

    // ==================== 我的记录 ====================

    /**
     * 分页查询当前用户的考试记录，按提交时间倒序。
     */
    @Override
    public PageDTO<ExamRecordVO> myRecords(PageQuery query) {
        Long employeeId = UserContext.getUser();
        if (employeeId == null) {
            throw new BizException(401, "请先登录");
        }

        Page<ExamRecord> page = examRecordMapper.selectPage(
                new Page<>(query.getPageNo(), query.getPageSize()),
                new LambdaQueryWrapper<ExamRecord>()
                        .eq(ExamRecord::getEmployeeId, employeeId)
                        .orderByDesc(ExamRecord::getCommitTime));

        List<Long> examIds = new ArrayList<>();
        for (ExamRecord record : page.getRecords()) {
            examIds.add(record.getExamId());
        }
        Map<Long, Exam> examById = examIds.isEmpty()
                ? Collections.emptyMap()
                : toMap(baseMapper.selectBatchIds(examIds), Exam::getId);

        List<ExamRecordVO> records = new ArrayList<>();
        for (ExamRecord record : page.getRecords()) {
            records.add(toExamRecordVO(record, examById.get(record.getExamId())));
        }
        return new PageDTO<>(page.getTotal(), page.getPages(), records);
    }

    private ExamRecordVO toExamRecordVO(ExamRecord record, Exam exam) {
        ExamRecordVO vo = new ExamRecordVO();
        vo.setId(record.getId());
        vo.setExamId(record.getExamId());
        vo.setExamName(exam == null ? null : exam.getName());
        vo.setScore(record.getScore());
        vo.setTotalScore(record.getTotalScore());
        vo.setDuration(record.getDuration());
        vo.setCommitTime(record.getCommitTime());
        vo.setStatus(record.getStatus());
        return vo;
    }

    // ==================== 统计 ====================

    /**
     * 统计考试数据。指定企业时临时切换到该企业的租户上下文，统计结束后还原，避免影响调用方后续操作。
     */
    @Override
    public ExamStatDTO stats(Long tenantId, Long examId) {
        Long statTenantId = tenantId == null ? TenantContext.getTenant() : tenantId;
        if (statTenantId == null || statTenantId == 0) {
            throw new BizException("缺少企业上下文");
        }

        Long previousTenant = TenantContext.getTenant();
        boolean switched = !Objects.equals(previousTenant, statTenantId);
        if (switched) {
            TenantContext.setTenant(statTenantId);
        }
        try {
            return buildStat(statTenantId, examId);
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

    /**
     * 汇总考试统计。调用前需已切换到目标企业的租户上下文。
     * 按顺序计算：参与人数、通过人数与通过率、平均分与分布、答题正确率与每题正确率。
     */
    private ExamStatDTO buildStat(Long statTenantId, Long examId) {
        List<ExamRecord> records = examRecordMapper.selectList(new LambdaQueryWrapper<ExamRecord>()
                .eq(ExamRecord::getTenantId, statTenantId)
                .eq(examId != null, ExamRecord::getExamId, examId));

        ExamStatDTO stat = new ExamStatDTO();
        stat.setTotalRecords((long) records.size());
        stat.setParticipantCount(countDistinctEmployees(records));
        stat.setScoreDistribution(emptyScoreDistribution());
        stat.setQuestionAccuracy(Collections.emptyList());

        // 没有考试记录时，统计值全部为 0
        if (records.isEmpty()) {
            stat.setPassCount(0L);
            stat.setPassRate(0D);
            stat.setAverageScore(0D);
            stat.setCorrectRate(0D);
            return stat;
        }

        // 同一员工多次考试只要有一次及格即计为通过
        Set<Long> passedEmployees = new HashSet<>();
        int[] buckets = new int[SCORE_BUCKET_COUNT];
        double scoreSum = 0D;
        for (ExamRecord record : records) {
            double normalized = normalizedScore(record);
            scoreSum += normalized;
            countIntoBucket(buckets, normalized);

            boolean passed = normalized >= PASS_SCORE;
            if (passed && record.getEmployeeId() != null) {
                passedEmployees.add(record.getEmployeeId());
            }
        }

        long passCount = passedEmployees.size();
        stat.setPassCount(passCount);
        stat.setPassRate(rate(passCount, stat.getParticipantCount()));
        stat.setAverageScore(round(scoreSum / records.size()));
        stat.setScoreDistribution(toDistribution(buckets));

        fillCorrectRateAndQuestionAccuracy(stat, statTenantId, records);
        return stat;
    }

    /** 统计参与考试的去重员工数（忽略员工 ID 为空的记录）。 */
    private long countDistinctEmployees(List<ExamRecord> records) {
        Set<Long> employeeIds = new HashSet<>();
        for (ExamRecord record : records) {
            if (record.getEmployeeId() != null) {
                employeeIds.add(record.getEmployeeId());
            }
        }
        return employeeIds.size();
    }

    /**
     * 把归一化分数放入对应区间，边界规则：
     * 0-59 为第 0 档，60-69 为第 1 档，依此类推，90 及以上为第 4 档。
     */
    private void countIntoBucket(int[] buckets, double normalized) {
        int index;
        if (normalized < 60D) {
            index = 0;
        } else if (normalized < 70D) {
            index = 1;
        } else if (normalized < 80D) {
            index = 2;
        } else if (normalized < 90D) {
            index = 3;
        } else {
            index = 4;
        }
        buckets[index]++;
    }

    /** 把五个区间的计数转换为前端需要的分布结构，区间名称与 countIntoBucket 保持一致。 */
    private List<ScoreDistributionDTO> toDistribution(int[] buckets) {
        return Arrays.asList(
                new ScoreDistributionDTO("0-59", (long) buckets[0]),
                new ScoreDistributionDTO("60-69", (long) buckets[1]),
                new ScoreDistributionDTO("70-79", (long) buckets[2]),
                new ScoreDistributionDTO("80-89", (long) buckets[3]),
                new ScoreDistributionDTO("90-100", (long) buckets[4]));
    }

    /**
     * 统计总体答题正确率，以及每道题的正确率。
     * 每题列表按正确率从低到高排列，便于发现难题。
     */
    private void fillCorrectRateAndQuestionAccuracy(ExamStatDTO stat, Long statTenantId, List<ExamRecord> records) {
        List<Long> recordIds = new ArrayList<>();
        for (ExamRecord record : records) {
            recordIds.add(record.getId());
        }
        List<ExamRecordDetail> details = examRecordDetailMapper.selectList(new LambdaQueryWrapper<ExamRecordDetail>()
                .eq(ExamRecordDetail::getTenantId, statTenantId)
                .in(ExamRecordDetail::getExamRecordId, recordIds));

        long correctCount = 0;
        // 每题的计数：total 为作答次数，correct 为答对次数
        Map<Long, long[]> countsByQuestion = new HashMap<>();
        for (ExamRecordDetail detail : details) {
            boolean correct = Boolean.TRUE.equals(detail.getCorrect());
            if (correct) {
                correctCount++;
            }
            long[] counts = countsByQuestion.computeIfAbsent(detail.getQuestionId(), key -> new long[2]);
            counts[0]++;
            if (correct) {
                counts[1]++;
            }
        }
        stat.setCorrectRate(rate(correctCount, details.size()));

        List<QuestionAccuracyDTO> questionStats = new ArrayList<>();
        List<Long> questionIds = new ArrayList<>(countsByQuestion.keySet());
        Map<Long, Question> questionById = questionIds.isEmpty()
                ? Collections.emptyMap()
                : toMap(questionMapper.selectBatchIds(questionIds), Question::getId);
        for (Map.Entry<Long, long[]> entry : countsByQuestion.entrySet()) {
            long total = entry.getValue()[0];
            long correct = entry.getValue()[1];
            QuestionAccuracyDTO dto = new QuestionAccuracyDTO();
            dto.setQuestionId(entry.getKey());
            Question question = questionById.get(entry.getKey());
            dto.setQuestionName(question == null ? null : question.getName());
            dto.setTotal(total);
            dto.setCorrectCount(correct);
            dto.setAccuracy(rate(correct, total));
            questionStats.add(dto);
        }
        questionStats.sort(Comparator.comparing(QuestionAccuracyDTO::getAccuracy));
        stat.setQuestionAccuracy(questionStats);
    }

    /** 归一化得分（百分制，保留两位小数）。总分为空或不大于 0 时返回 0。 */
    private double normalizedScore(ExamRecord record) {
        int score = record.getScore() == null ? 0 : record.getScore();
        int totalScore = record.getTotalScore() == null ? 0 : record.getTotalScore();
        if (totalScore <= 0) {
            return 0D;
        }
        return round(score * 100D / totalScore);
    }

    /** 比率（百分比，保留两位小数）；分母不大于 0 时返回 0。 */
    private double rate(long numerator, long denominator) {
        if (denominator <= 0) {
            return 0D;
        }
        return round(numerator * 100D / denominator);
    }

    /** 保留两位小数。 */
    private double round(double value) {
        return Math.round(value * 100D) / 100D;
    }

    private List<ScoreDistributionDTO> emptyScoreDistribution() {
        return toDistribution(new int[SCORE_BUCKET_COUNT]);
    }

    // ==================== 答卷详情 ====================

    /**
     * 查看某次考试记录的逐题详情。题目或标准答案已被删除的明细会被跳过。
     */
    @Override
    public List<ExamResultVO> recordDetail(Long recordId) {
        Long employeeId = UserContext.getUser();
        ExamRecord record = examRecordMapper.selectById(recordId);
        if (employeeId == null || record == null || !employeeId.equals(record.getEmployeeId())) {
            throw new BizException("考试记录不存在");
        }
        List<ExamRecordDetail> details = examRecordDetailMapper.selectList(new LambdaQueryWrapper<ExamRecordDetail>()
                .eq(ExamRecordDetail::getExamRecordId, recordId));
        if (details.isEmpty()) {
            return Collections.emptyList();
        }

        List<Long> questionIds = new ArrayList<>();
        for (ExamRecordDetail detail : details) {
            questionIds.add(detail.getQuestionId());
        }
        Map<Long, Question> questionMap = toMap(questionMapper.selectBatchIds(questionIds), Question::getId);
        Map<Long, QuestionDetail> detailMap = toMap(questionDetailMapper.selectBatchIds(questionIds), QuestionDetail::getId);

        List<ExamResultVO> results = new ArrayList<>();
        for (ExamRecordDetail answered : details) {
            Question question = questionMap.get(answered.getQuestionId());
            QuestionDetail questionDetail = detailMap.get(answered.getQuestionId());
            if (question == null || questionDetail == null) {
                continue;
            }
            int score = answered.getScore() == null ? 0 : answered.getScore();
            results.add(buildResult(question, questionDetail, answered.getAnswer(),
                    Boolean.TRUE.equals(answered.getCorrect()), score));
        }
        return results;
    }

    /** 组装单题的批阅结果，包含正确答案与解析。 */
    private ExamResultVO buildResult(Question question, QuestionDetail questionDetail,
                                     String userAnswer, boolean correct, int score) {
        ExamResultVO vo = new ExamResultVO();
        vo.setQuestionId(question.getId());
        vo.setName(question.getName());
        vo.setType(question.getType());
        vo.setOptions(questionDetail.getOptions());
        vo.setUserAnswer(userAnswer);
        vo.setCorrectAnswer(questionDetail.getAnswer());
        vo.setAnalysis(questionDetail.getAnalysis());
        vo.setCorrect(correct);
        vo.setScore(score);
        return vo;
    }

    // ==================== 答案判定 ====================

    /**
     * 判断用户答案是否正确。
     * <p>判断题（type=4）：标准答案 "1" 表示“正确”，用户答 "true" 才算对；
     * 其他题型：多选答案按逗号拆分、去空白、排序后比较，因此选项顺序不影响结果。</p>
     */
    private boolean isCorrect(Integer type, String userAnswer, String correctAnswer) {
        if (userAnswer == null || correctAnswer == null) {
            return false;
        }
        if (type != null && type == TYPE_JUDGE) {
            boolean expectTrue = "1".equals(correctAnswer.trim());
            return String.valueOf(expectTrue).equalsIgnoreCase(userAnswer.trim());
        }
        return normalizeAnswer(userAnswer).equals(normalizeAnswer(correctAnswer));
    }

    /** 标准化答案：按逗号拆分，去除空白和空项，排序后重新拼接。 */
    private String normalizeAnswer(String answer) {
        List<String> parts = new ArrayList<>();
        for (String part : answer.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                parts.add(trimmed);
            }
        }
        Collections.sort(parts);
        return String.join(",", parts);
    }

    // ==================== 工具方法 ====================

    /** 读取当前租户 ID，缺失时抛出业务异常。 */
    private Long requireTenant() {
        Long tenantId = TenantContext.getTenant();
        if (tenantId == null || tenantId == 0) {
            throw new BizException("缺少企业上下文");
        }
        return tenantId;
    }

    /** 读取当前登录用户 ID，未登录时抛出 401 业务异常。 */
    private Long requireUser() {
        Long userId = UserContext.getUser();
        if (userId == null) {
            throw new BizException(401, "请先登录");
        }
        return userId;
    }

    /** 把实体列表转为以主键为 key 的 Map。 */
    private <K, V> Map<K, V> toMap(List<V> list, Function<V, K> keyGetter) {
        Map<K, V> map = new HashMap<>();
        for (V item : list) {
            map.put(keyGetter.apply(item), item);
        }
        return map;
    }
}
