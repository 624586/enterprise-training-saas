package com.saas.api.dto.user;

import lombok.Data;

/**
 * 用户简要资料。
 */
@Data
public class UserProfileDTO {
    private Long id;
    private String phone;
    private String name;
    private String icon;
    private Integer status;
    private String platformRole;
}
