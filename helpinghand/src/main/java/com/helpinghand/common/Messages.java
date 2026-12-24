package com.helpinghand.common;

import org.springframework.context.MessageSource;
import org.springframework.context.NoSuchMessageException;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * 文案多语言入口。
 * <p>
 * 所有后端提示、错误、枚举标签、公告与推荐理由统一走这里取值，
 * 语言由请求的 {@code Accept-Language} 或 {@code ?lang=} 参数决定（见 {@code I18nConfig}）。
 * 资源文件：{@code classpath:i18n/messages_zh_CN.properties} 与 {@code messages_en.properties}。
 * <p>
 * 缺失 key 时不抛异常：开发阶段直接返回 key 本身，前端会回退到中文，避免接口 500。
 */
@Component
public final class Messages {

    private static MessageSource source;

    public Messages(MessageSource messageSource) {
        Messages.source = messageSource;
    }

    public static String t(String key, Object... args) {
        if (source == null || key == null || key.isBlank()) {
            return key;
        }
        try {
            return source.getMessage(key, args, LocaleContextHolder.getLocale());
        } catch (NoSuchMessageException e) {
            return key;
        }
    }

    /** 是否存在该 key（用于「字段校验提示」这类可选映射） */
    public static boolean has(String key) {
        if (source == null || key == null || key.isBlank()) {
            return false;
        }
        try {
            source.getMessage(key, null, LocaleContextHolder.getLocale());
            return true;
        } catch (NoSuchMessageException e) {
            return false;
        }
    }

    /** 当前请求语言，便于需要自行判断分支的少数场景 */
    public static Locale locale() {
        return LocaleContextHolder.getLocale();
    }

    public static boolean isEnglish() {
        return Locale.US.getLanguage().equals(locale().getLanguage())
                || "en".equalsIgnoreCase(locale().getLanguage());
    }
}
