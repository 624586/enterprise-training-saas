package com.saas.common.domain;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 统一响应结果。
 *
 * @param <T> 业务数据类型
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class R<T> implements Serializable {

    /** 业务状态码：200 成功，其他为失败 */
    private int code;

    /** 提示信息 */
    private String msg;

    /** 业务数据 */
    private T data;

    /** 成功（带数据） */
    public static <T> R<T> ok(T data) {
        return new R<>(200, "OK", data);
    }

    /** 成功（无数据） */
    public static <T> R<T> ok() {
        return ok(null);
    }

    /** 失败（默认 500） */
    public static <T> R<T> error(String msg) {
        return new R<>(500, msg, null);
    }

    /** 失败（自定义状态码） */
    public static <T> R<T> error(int code, String msg) {
        return new R<>(code, msg, null);
    }
}
