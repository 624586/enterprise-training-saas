package com.saas.exam.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.saas.api.client.MemberClient;
import com.saas.api.client.RoleClient;
import com.saas.api.dto.stat.MemberSimpleDTO;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.common.exception.BizException;
import com.saas.common.utils.TenantContext;
import com.saas.common.utils.UserContext;
import com.saas.exam.domain.dto.QuestionFormDTO;
import com.saas.exam.domain.po.Question;
import com.saas.exam.domain.po.QuestionDetail;
import com.saas.exam.domain.vo.QuestionTakeVO;
import com.saas.exam.mapper.QuestionDetailMapper;
import com.saas.exam.mapper.QuestionMapper;
import com.saas.exam.service.IQuestionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 题目业务实现。
 * <p>题目本体（名称、题型、分值）与答案解析（选项、标准答案、解析）分两张表存储，
 * 两者使用同一个主键 ID，列表查询时需要分别读取。</p>
 */
@Service
@RequiredArgsConstructor
public class QuestionServiceImpl extends ServiceImpl<QuestionMapper, Question> implements IQuestionService {

    /** 默认难度：1 */
    private static final int DEFAULT_DIFFICULTY = 1;
    /** 默认分值：5 */
    private static final int DEFAULT_SCORE = 5;

    private final QuestionDetailMapper detailMapper;
    private final MemberClient memberClient;
    private final RoleClient roleClient;

    @Override
    @Transactional
    public Long createQuestion(QuestionFormDTO dto) {
        Long tenantId = TenantContext.getTenant();
        if (tenantId == null || tenantId == 0) {
            throw new BizException("缺少企业上下文");
        }

        Question question = new Question()
                .setTenantId(tenantId)
                .setName(dto.getName())
                .setType(dto.getType())
                .setDifficulty(dto.getDifficulty() == null ? DEFAULT_DIFFICULTY : dto.getDifficulty())
                .setScore(dto.getScore() == null ? DEFAULT_SCORE : dto.getScore())
                .setCreateBy(UserContext.getUser());
        save(question);

        // 答案详情与题目共用主键，因此必须在题目保存后写入
        QuestionDetail detail = new QuestionDetail()
                .setId(question.getId())
                .setOptions(dto.getOptions())
                .setAnswer(dto.getAnswer())
                .setAnalysis(dto.getAnalysis());
        detailMapper.insert(detail);
        return question.getId();
    }

    /**
     * 读取当前企业题目的完整编辑内容，答案只通过管理端编辑接口返回。
     */
    @Override
    public QuestionFormDTO getQuestionForEditing(Long questionId) {
        requireTenantAdmin();
        Question question = getQuestionInCurrentTenant(questionId);
        QuestionDetail detail = detailMapper.selectById(questionId);

        QuestionFormDTO dto = new QuestionFormDTO();
        dto.setName(question.getName());
        dto.setType(question.getType());
        dto.setDifficulty(question.getDifficulty() == null ? DEFAULT_DIFFICULTY : question.getDifficulty());
        dto.setScore(question.getScore() == null ? DEFAULT_SCORE : question.getScore());
        dto.setOptions(detail == null || detail.getOptions() == null
                ? Collections.emptyList() : detail.getOptions());
        dto.setAnswer(detail == null || detail.getAnswer() == null ? "" : detail.getAnswer());
        dto.setAnalysis(detail == null || detail.getAnalysis() == null ? "" : detail.getAnalysis());
        return dto;
    }

    /**
     * 修改题干与答案详情。先按当前租户读取题目，再更新无租户字段的详情表，避免跨企业访问。
     */
    @Override
    @Transactional
    public Boolean updateQuestion(Long questionId, QuestionFormDTO dto) {
        requireTenantAdmin();
        Question question = getQuestionInCurrentTenant(questionId);
        question.setName(dto.getName().trim())
                .setType(dto.getType())
                .setDifficulty(dto.getDifficulty() == null ? question.getDifficulty() : dto.getDifficulty())
                .setScore(dto.getScore() == null ? question.getScore() : dto.getScore());
        updateById(question);

        QuestionDetail detail = new QuestionDetail()
                .setId(questionId)
                .setOptions(dto.getOptions() == null ? Collections.emptyList() : dto.getOptions())
                .setAnswer(dto.getAnswer() == null ? "" : dto.getAnswer())
                .setAnalysis(dto.getAnalysis() == null ? "" : dto.getAnalysis());
        if (detailMapper.selectById(questionId) == null) {
            detailMapper.insert(detail);
        } else {
            detailMapper.updateById(detail);
        }
        return true;
    }

    /** 校验当前用户是当前企业管理员，防止员工通过通用考试权限读取题目答案。 */
    private void requireTenantAdmin() {
        Long tenantId = TenantContext.getTenant();
        Long userId = UserContext.getUser();
        if (tenantId == null || tenantId == 0 || userId == null) {
            throw new BizException("缺少企业或用户上下文");
        }

        R<MemberSimpleDTO> memberResult = memberClient.getMember(tenantId, userId);
        if (memberResult == null || memberResult.getCode() != 200 || memberResult.getData() == null) {
            throw new BizException("无权操作题库");
        }
        R<Long> adminRoleResult = roleClient.getOrCreateAdmin(tenantId);
        if (adminRoleResult == null || adminRoleResult.getCode() != 200 || adminRoleResult.getData() == null
                || !Objects.equals(memberResult.getData().getRoleId(), adminRoleResult.getData())) {
            throw new BizException("仅企业管理员可以修改题库题目");
        }
    }

    /** 仅允许读取当前企业的题目。 */
    private Question getQuestionInCurrentTenant(Long questionId) {
        Long tenantId = TenantContext.getTenant();
        if (tenantId == null || tenantId == 0) {
            throw new BizException("缺少企业上下文");
        }
        Question question = getById(questionId);
        if (question == null) {
            throw new BizException("题目不存在或无权访问");
        }
        return question;
    }

    /**
     * 分页查询题目列表，每道题附带选项内容。
     * 选项按题目 ID 逐条查询，题目缺少选项记录时选项为空。
     */
    @Override
    public PageDTO<QuestionTakeVO> pageQuestions(PageQuery query) {
        Page<Question> page = lambdaQuery()
                .orderByDesc(Question::getCreateTime)
                .page(new Page<>(query.getPageNo(), query.getPageSize()));

        List<QuestionTakeVO> list = new ArrayList<>();
        for (Question question : page.getRecords()) {
            QuestionTakeVO vo = new QuestionTakeVO();
            vo.setId(question.getId());
            vo.setName(question.getName());
            vo.setType(question.getType());
            vo.setScore(question.getScore());

            QuestionDetail detail = detailMapper.selectById(question.getId());
            vo.setOptions(detail == null ? null : detail.getOptions());
            list.add(vo);
        }
        return new PageDTO<>(page.getTotal(), page.getPages(), list);
    }
}
