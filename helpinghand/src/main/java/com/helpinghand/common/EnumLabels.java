package com.helpinghand.common;

import java.util.Map;

/**
 * 枚举展示文案。
 * <p>
 * 数据库与接口里的状态、分类、角色等枚举值本身是中文（保持表结构与业务不变），
 * 后端在生成「展示文案」时通过这里翻译；前端也有一套等价映射，两边词表保持一致。
 * 未收录的值原样返回（多为 UGC 内容）。
 */
public final class EnumLabels {

    private static final Map<String, String> STATUS = Map.of(
            "招募中", "recruiting",
            "待接单", "unclaimed",
            "进行中", "doing",
            "待处理", "processing",
            "已完成", "completed",
            "已关闭", "closed",
            "已取消", "cancelled",
            "匹配中", "matching"
    );

    private static final Map<String, String> CATEGORY = Map.of(
            "生活帮助", "life",
            "代买代办", "errand",
            "技能服务", "skill",
            "学习辅导", "study",
            "陪伴关怀", "company",
            "其他帮助", "other",
            "其他", "other"
    );

    private static final Map<String, String> ROLE = Map.of(
            "普通用户", "user",
            "互助达人", "helper",
            "帮助者", "helper",
            "邻居", "helper",
            "管理员", "admin"
    );

    private EnumLabels() {
    }

    public static String status(String value) {
        return label("status", STATUS, value);
    }

    public static String category(String value) {
        return label("category", CATEGORY, value);
    }

    public static String role(String value) {
        return label("role", ROLE, value);
    }

    private static String label(String type, Map<String, String> map, String value) {
        if (value == null || value.isBlank()) {
            return value;
        }
        String code = map.get(value);
        return code == null ? value : Messages.t("enum." + type + "." + code);
    }
}
