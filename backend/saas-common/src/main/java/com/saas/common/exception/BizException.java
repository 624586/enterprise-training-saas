package com.saas.common.exception;

import lombok.Getter;

/**
 * 业务异常。
 * <p>业务代码遇到可预期的错误（如数据不存在、状态不允许）时抛出，
 * 由 CommonExceptionAdvice 统一转换为 R 返回给前端。</p>
 */
@Getter
public class BizException extends RuntimeException {

    /** 业务状态码，默认 500 */
    private static final int DEFAULT_CODE = 500;

    /** 业务状态码 */
    private final int code;

    public BizException(String message) {
        this(DEFAULT_CODE, message);
    }

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }
}
