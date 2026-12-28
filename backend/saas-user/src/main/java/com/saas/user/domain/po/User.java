package com.saas.user.domain.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户账号。
 * <p>用户是全局的，不归属某个企业；企业归属关系见 member 表。</p>
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("user")
public class User implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 手机号（唯一） */
    private String phone;

    /** 用户名 */
    private String username;

    /** 密码（加密存储） */
    private String password;

    /** 姓名 */
    private String name;

    /** 头像 */
    private String icon;

    /** 性别：0 男 1 女 */
    private Integer gender;

    /** 状态：1 正常 0 禁用 */
    private Integer status;

    /** 平台角色：NONE / PLATFORM_OPS / PLATFORM_ADMIN */
    private String platformRole;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}
