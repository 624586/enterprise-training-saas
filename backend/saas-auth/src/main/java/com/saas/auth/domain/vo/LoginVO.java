package com.saas.auth.domain.vo;

import com.saas.api.dto.auth.RoleDTO;
import com.saas.api.dto.auth.TenantAccessDTO;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.List;

/**
 * 登录结果。
 */
@Data
@ApiModel(description = "登录结果")
public class LoginVO {
    private String token;
    private Long userId;
    private String name;
    private String realm;
    private Long defaultTenantId;
    private String platformRole;
    private List<RoleDTO> roles;
    private List<TenantAccessDTO> tenants;
}
