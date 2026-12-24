package com.helpinghand.common;

import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理：业务异常返回可读提示，其余异常记录日志。
 * <p>
 * 所有提示均按请求语言生成，并附带 messageKey 供前端自行本地化；
 * 字段校验优先使用 {@code validation.<field>} 映射，缺失时回退通用文案。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final String VALIDATION_FALLBACK = "error.validation";

    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusiness(BusinessException e) {
        return Result.fail(e.getCode(), e.getMessageKey(), e.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleValidation(MethodArgumentNotValidException e) {
        FieldError fieldError = e.getBindingResult().getFieldError();
        String fieldKey = fieldError == null ? null : "validation." + fieldError.getField();
        if (fieldKey != null && Messages.has(fieldKey)) {
            return Result.error(400, fieldKey);
        }
        return Result.error(400, VALIDATION_FALLBACK);
    }

    @ExceptionHandler(Exception.class)
    public Result<Void> handleException(Exception e) {
        log.error("接口执行异常", e);
        return Result.error(500, "error.server");
    }
}
