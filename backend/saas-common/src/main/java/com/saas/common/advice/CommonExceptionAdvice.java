package com.saas.common.advice;

import com.saas.common.domain.R;
import com.saas.common.exception.BizException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理：把业务异常、参数校验异常与未知异常统一转换为 R 返回。
 * <p>未知异常只在日志中输出堆栈，返回给前端的信息统一为“系统内部异常”，不泄露内部细节。</p>
 */
@Slf4j
@RestControllerAdvice
public class CommonExceptionAdvice {

    private static final int HTTP_BAD_REQUEST = 400;
    private static final int HTTP_INTERNAL_ERROR = 500;

    /** 业务异常：使用异常中携带的状态码与提示信息。 */
    @ExceptionHandler(BizException.class)
    public R<Void> handleBiz(BizException e) {
        return R.error(e.getCode(), e.getMessage());
    }

    /** 参数校验失败：返回第一个字段的校验提示。 */
    @ExceptionHandler(BindException.class)
    public R<Void> handleValid(BindException e) {
        FieldError fieldError = e.getBindingResult().getFieldError();
        String message = fieldError == null ? "参数校验失败" : fieldError.getDefaultMessage();
        return R.error(HTTP_BAD_REQUEST, message);
    }

    /** 兜底处理：记录完整堆栈，对外只返回通用提示。 */
    @ExceptionHandler(Exception.class)
    public R<Void> handleOther(Exception e) {
        log.error("系统异常", e);
        return R.error(HTTP_INTERNAL_ERROR, "系统内部异常");
    }
}
