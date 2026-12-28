package com.saas.user.domain.dto;

import io.swagger.annotations.ApiModel;
import lombok.Data;

/**
 * 成员资料更新参数。
 */
@Data
@ApiModel("成员资料更新参数")
public class MemberUpdateDTO {
    private Long departmentId;
    private Long roleId;
    private String employeeNo;
    private Integer status;
}