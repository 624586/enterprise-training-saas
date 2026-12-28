package com.saas.user.domain.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 批量导入结果。
 */
@Data
@ApiModel(description = "批量导入结果")
public class MemberImportResultVO {
    private Integer total;
    private Integer success = 0;
    private Integer skipped = 0;
    private Integer failed = 0;
    private List<String> errors = new ArrayList<>();
}
