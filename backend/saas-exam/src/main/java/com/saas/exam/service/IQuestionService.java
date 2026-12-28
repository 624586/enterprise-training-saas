package com.saas.exam.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.exam.domain.dto.QuestionFormDTO;
import com.saas.exam.domain.po.Question;
import com.saas.exam.domain.vo.QuestionTakeVO;

/**
 * 题目业务接口。
 */
public interface IQuestionService extends IService<Question> {

    Long createQuestion(QuestionFormDTO dto);

    QuestionFormDTO getQuestionForEditing(Long questionId);

    Boolean updateQuestion(Long questionId, QuestionFormDTO dto);

    PageDTO<QuestionTakeVO> pageQuestions(PageQuery query);
}
