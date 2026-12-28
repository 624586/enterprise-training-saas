package com.saas.api.dto.user;

import lombok.Data;

/**
 * 用户认证信息（服务间调用，含密码）。
 */
@Data
public class UserAuthDTO {
    private Long id;
    private String phone;
    private String password;
    private String name;
    private Integer status;
    private String platformRole;
}
