package com.helpinghand.common;

import lombok.Getter;

/**
 * 业务异常，统一由 GlobalExceptionHandler 转换为 Result。
 * <p>
 * 构造参数传入的是 i18n key（见 {@code i18n/messages_*.properties}），
 * 异常消息按当前请求语言生成，同时把 key 透出给前端做二次本地化。
 */
@Getter
public class BusinessException extends RuntimeException {

    private final int code;
    private final String messageKey;
    private final Object[] args;

    public BusinessException(String messageKey, Object... args) {
        this(400, messageKey, args);
    }

    public BusinessException(int code, String messageKey, Object... args) {
        super(Messages.t(messageKey, args == null ? new Object[0] : args));
        this.code = code;
        this.messageKey = messageKey;
        this.args = args;
    }
}
