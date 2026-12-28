package com.saas.exam.domain.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 证书信息。
 */
@Data
public class CertificateVO {
    private Long id;
    private Long examRecordId;
    private String name;
    private String url;
    private LocalDateTime issueTime;
}
