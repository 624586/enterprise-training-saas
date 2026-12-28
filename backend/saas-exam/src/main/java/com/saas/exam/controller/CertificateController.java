package com.saas.exam.controller;

import com.saas.common.domain.R;
import com.saas.exam.domain.vo.CertificateVO;
import com.saas.exam.service.IExamService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 证书接口：员工查看自己的合格证书。
 * <p>证书由正式考试通过后自动签发，这里只提供查询。</p>
 */
@Api(tags = "证书")
@RestController
@RequestMapping("/certificates")
@RequiredArgsConstructor
public class CertificateController {

    private final IExamService examService;

    @ApiOperation("我的证书")
    @GetMapping("/my")
    public R<List<CertificateVO>> myCertificates() {
        return R.ok(examService.myCertificates());
    }

    @ApiOperation("证书详情")
    @GetMapping("/{id}")
    public R<CertificateVO> detail(@PathVariable("id") Long id) {
        return R.ok(examService.certificateDetail(id));
    }
}
