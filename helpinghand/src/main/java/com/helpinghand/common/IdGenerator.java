package com.helpinghand.common;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 演示用编号生成器：前缀 + yyMMddHHmmss + 3 位随机数。
 */
public final class IdGenerator {

    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("MM-dd HH:mm");
    private static final DateTimeFormatter FULL = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private IdGenerator() {
    }

    public static String next(String prefix) {
        return prefix + LocalDateTime.now().format(FULL) + String.format("%03d", ThreadLocalRandom.current().nextInt(1000));
    }

    public static String taskId() {
        return next("DS");
    }

    public static String orderId() {
        return next("OD");
    }

    public static String matchId() {
        return next("MT");
    }

    public static String evaluationId() {
        return next("EV");
    }

    public static String messageId() {
        return next("MS");
    }

    public static String userId() {
        return next("U");
    }

    public static String supportMessageId() {
        return next("CS");
    }

    /** 页面展示用时间，例如 12-20 09:12 */
    public static String minuteText(LocalDateTime time) {
        return time.format(MINUTE);
    }
}
