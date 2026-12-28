package com.saas.exam.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.saas.api.dto.stat.ExamStatDTO;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.exam.domain.dto.ExamFormDTO;
import com.saas.exam.domain.dto.SubmitExamDTO;
import com.saas.exam.domain.po.Exam;
import com.saas.exam.domain.vo.CertificateVO;
import com.saas.exam.domain.vo.ExamRecordVO;
import com.saas.exam.domain.vo.ExamResultVO;
import com.saas.exam.domain.vo.ExamTakeVO;

import java.util.List;

/**
 * 考试业务接口。
 */
public interface IExamService extends IService<Exam> {

    Long createExam(ExamFormDTO dto);

    boolean updateExam(Long examId, ExamFormDTO dto);

    ExamTakeVO getExamBySection(Long sectionId);

    ExamTakeVO getExamForAuthoring(Long sectionId);

    List<ExamResultVO> submit(Long examId, SubmitExamDTO dto);

    PageDTO<ExamRecordVO> myRecords(PageQuery query);

    List<ExamResultVO> recordDetail(Long recordId);

    ExamStatDTO stats(Long tenantId, Long examId);

    List<CertificateVO> myCertificates();

    CertificateVO certificateDetail(Long id);
}
