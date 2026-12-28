package com.saas.common.constants;

/**
 * 全局常量。
 */
public interface Constant {

    /** 网关注入的当前用户 ID 请求头 */
    String USER_HEADER = "user-info";

    /** 网关注入的当前企业 ID 请求头 */
    String TENANT_HEADER = "tenant-id";

    /** 创建时间字段名（数据库列） */
    String DATA_FIELD_NAME_CREATE_TIME = "create_time";

    /** 更新时间字段名（数据库列） */
    String DATA_FIELD_NAME_UPDATE_TIME = "update_time";
}
