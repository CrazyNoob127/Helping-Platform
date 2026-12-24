package com.helpinghand.common;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 统一响应结构：{ code, message, data, messageKey }
 * 约定 code=200 表示成功，其余为业务失败。
 * <p>
 * message 为当前语言的可读文案；messageKey 为稳定的 i18n key，
 * 前端可据此自行切换语言（不影响既有只读 message 的调用方）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "统一响应结构")
public class Result<T> {

    @Schema(description = "状态码，200 表示成功")
    private int code;

    @Schema(description = "提示信息（按请求语言返回）")
    private String message;

    @Schema(description = "业务数据")
    private T data;

    @Schema(description = "提示信息的 i18n key")
    private String messageKey;

    public Result(int code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public static <T> Result<T> success(T data) {
        return ok("common.success", null, data);
    }

    public static <T> Result<T> success() {
        return ok("common.success", null, null);
    }

    /** messageKey 为 i18n key，message 按其当前语言生成 */
    public static <T> Result<T> success(String messageKey, T data) {
        return ok(messageKey, null, data);
    }

    public static <T> Result<T> success(String messageKey, Object[] args, T data) {
        return ok(messageKey, args, data);
    }

    public static <T> Result<T> ok(String messageKey, Object[] args, T data) {
        return new Result<>(200, Messages.t(messageKey, args == null ? new Object[0] : args), data, messageKey);
    }

    public static <T> Result<T> error(int code, String messageKey) {
        return new Result<>(code, Messages.t(messageKey), null, messageKey);
    }

    public static <T> Result<T> error(int code, String messageKey, Object[] args) {
        return new Result<>(code, Messages.t(messageKey, args == null ? new Object[0] : args), null, messageKey);
    }

    /** 异常处理用：文案已按当前语言生成，但保留 key 供前端二次本地化 */
    public static <T> Result<T> fail(int code, String messageKey, String message) {
        return new Result<>(code, message, null, messageKey);
    }

    public static <T> Result<T> error(String message) {
        return error(400, message);
    }
}
