package com.saas.user.domain.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotEmpty;
import java.util.List;

/**
 * 批量导入成员参数。
 */
@Data
@ApiModel(description = "批量导入成员")
public class MemberImportDTO {

    @ApiModelProperty("默认部门 id")
    private Long departmentId;

    @ApiModelProperty("默认角色 id")
    private Long roleId;

    @Valid
    @NotEmpty(message = "导入成员不能为空")
    private List<ImportItem> members;

    @Data
    @ApiModel(description = "导入成员项")
    public static class ImportItem {
        @NotBlank(message = "成员姓名不能为空")
        private String name;
        @NotBlank(message = "手机号不能为空")
        private String phone;
        private String password;
        private Long departmentId;
        private Long roleId;
        private String employeeNo;
        private Integer status = 1;
    }
}
