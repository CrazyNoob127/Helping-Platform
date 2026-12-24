package com.helpinghand.common;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 「识别的文字（语种）」组装与解析。
 * <p>
 * 规则与前端 utils/lidFormat.ts、Python ollama_service/prompt_builder.py 完全一致：
 * 全角括号；幂等（末尾已有同一语种后缀不重复追加）；不改写、不转义用户原文中的括号。
 */
public final class TextWithLanguage {

    private static final String OPEN = "（";
    private static final String CLOSE = "）";
    private static final Pattern SUFFIX = Pattern.compile("（([^（）]{1,24})）\\s*$");
    private static final Pattern CONTROL = Pattern.compile("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F\\x7F]");

    private TextWithLanguage() {
    }

    /** 拼接为 ``文字（语种）``；语种为空时原样返回正文。 */
    public static String format(String text, String languageName) {
        String body = clean(text);
        String name = languageName == null ? "" : languageName.trim();
        if (body.isEmpty() || name.isEmpty()) {
            return body;
        }
        if (body.endsWith(OPEN + name + CLOSE) || body.endsWith("(" + name + ")")) {
            return body;
        }
        return body + OPEN + name + CLOSE;
    }

    /** 解析末尾的（语种）；没有后缀时 languageName 为空串。 */
    public static Parsed parse(String value) {
        String raw = value == null ? "" : value.trim();
        Matcher matcher = SUFFIX.matcher(raw);
        if (!matcher.find()) {
            return new Parsed(raw, "");
        }
        return new Parsed(raw.substring(0, matcher.start()).trim(), matcher.group(1).trim());
    }

    public static String strip(String value) {
        return parse(value).text();
    }

    /** 去控制字符并 trim；长度超出返回 null（由调用方抛对应业务异常）。 */
    public static String normalize(String raw, int maxLength) {
        String cleaned = clean(raw);
        if (cleaned.length() > maxLength) {
            return null;
        }
        return cleaned;
    }

    private static String clean(String raw) {
        if (raw == null) {
            return "";
        }
        return CONTROL.matcher(raw).replaceAll("").trim();
    }

    public record Parsed(String text, String languageName) {
    }
}