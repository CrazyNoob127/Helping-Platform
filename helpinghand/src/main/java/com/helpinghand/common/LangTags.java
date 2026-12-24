package com.helpinghand.common;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 沟通语言标签（用户自由填写）的规范化、基础校验与宽松匹配。
 * <p>
 * 设计约定：
 * <ul>
 *   <li>语言标签不再使用固定枚举，用户可填写「中文 / 英语 / 粤语 / 中英双语 / 手语」等任意文本；</li>
 *   <li>数据库仍按逗号分隔存储（{@code reward_task.lang_tags} / {@code sys_user.lang_tags}），
 *       不改变既有表结构与接口路径；</li>
 *   <li>规范化：trim、去空、压空格、忽略大小写去重；数量上限 {@value #MAX_TAGS} 个，单标签上限 {@value #MAX_LENGTH} 个字符；</li>
 *   <li>匹配：子串包含 + 全半角归一 + 忽略大小写 + 常见同义词（中英文写法互通），
 *       只用于筛选 / 匹配排序，不改写用户填写的原文。</li>
 * </ul>
 */
public final class LangTags {

    /** 单个任务 / 用户最多登记的沟通语言标签数量 */
    public static final int MAX_TAGS = 5;

    /** 单个语言标签的最大字符数（按码点计算） */
    public static final int MAX_LENGTH = 16;

    /** 非法字符：HTML/脚本符号、引号、反斜杠、等号，以及用于分隔存储的逗号 / 分号 / 顿号 */
    private static final Pattern ILLEGAL = Pattern.compile("[<>\"'`\\\\=,，、;；]");
    private static final Pattern CONTROL = Pattern.compile("[\\p{Cntrl}]");
    private static final Pattern SPACES = Pattern.compile("[\\s\\u3000]+");

    /**
     * 同义词分组：同一组内任意写法都视为同一种沟通语言（仅用于匹配，不做展示替换）。
     * 索引 0=中文，1=英语，5=中英双语（双语同时具备中文与英语能力）。
     */
    private static final List<Set<String>> SYNONYM_GROUPS = List.of(
            Set.of("中文", "汉语", "华语", "普通话", "国语", "中文普通话", "chinese", "mandarin", "zh", "zh-cn", "zh_cn", "cn", "zho", "chi"),
            Set.of("英语", "英文", "英语口语", "英文口语", "english", "en", "en-us", "en_us", "eng", "spoken english"),
            Set.of("粤语", "广东话", "白话", "cantonese", "yue", "zh-hk"),
            Set.of("四川话", "川话", "四川方言", "sichuanese", "sichuan dialect"),
            Set.of("手语", "手语翻译", "中国手语", "sign language", "sign", "asl"),
            Set.of("中英双语", "双语", "中英文", "中英", "bilingual", "chinese and english", "zh-en"),
            Set.of("日语", "日文", "japanese", "ja", "jp"),
            Set.of("韩语", "韩文", "korean", "ko", "kr"),
            Set.of("上海话", "沪语", "shanghainese"),
            Set.of("客家话", "hakka"),
            Set.of("东北话", "dongbei")
    );
    private static final int GROUP_ZH = 0;
    private static final int GROUP_EN = 1;
    private static final int GROUP_BILINGUAL = 5;

    private LangTags() {
    }

    /** 拆分存储串（逗号 / 顿号 / 分号分隔）→ 列表；null 或空串返回空列表，绝不返回 null */
    public static List<String> split(String text) {
        List<String> list = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return list;
        }
        for (String part : text.split("[,，、;；]")) {
            String item = part.strip();
            if (!item.isEmpty() && !list.contains(item)) {
                list.add(item);
            }
        }
        return list;
    }

    /** 列表 → 存储串（逗号分隔） */
    public static String join(List<String> tags) {
        if (tags == null || tags.isEmpty()) {
            return "";
        }
        return String.join(",", tags);
    }

    /**
     * 规范化 + 基础校验。非法输入抛出带 error code 与 i18n key 的 {@link BusinessException}。
     */
    public static List<String> normalize(List<String> input) {
        List<String> result = new ArrayList<>();
        if (input == null || input.isEmpty()) {
            return result;
        }
        Set<String> seen = new LinkedHashSet<>();
        for (String raw : input) {
            if (raw == null) {
                continue;
            }
            String cleaned = clean(raw);
            if (cleaned.isEmpty()) {
                continue;
            }
            if (cleaned.codePointCount(0, cleaned.length()) > MAX_LENGTH) {
                throw new BusinessException(400, "task.langTagTooLong", MAX_LENGTH);
            }
            if (ILLEGAL.matcher(cleaned).find()) {
                throw new BusinessException(400, "task.langTagIllegal");
            }
            if (seen.add(matchKey(cleaned))) {
                result.add(cleaned);
                if (result.size() > MAX_TAGS) {
                    throw new BusinessException(400, "task.langTagTooMany", MAX_TAGS);
                }
            }
        }
        return result;
    }

    private static String clean(String raw) {
        String s = CONTROL.matcher(raw).replaceAll(" ");
        return SPACES.matcher(s).replaceAll(" ").strip();
    }

    /** 匹配用的规范形式：全半角统一（NFKC）+ 小写 + 去空白 */
    public static String matchKey(String raw) {
        if (raw == null) {
            return "";
        }
        String s = Normalizer.normalize(raw, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        return SPACES.matcher(s).replaceAll("");
    }

    /** 单个标签与单个关键词是否匹配（子串 / 忽略大小写 / 全半角 / 同义词） */
    public static boolean matches(String tag, String keyword) {
        String a = matchKey(tag);
        String b = matchKey(keyword);
        if (a.isEmpty() || b.isEmpty()) {
            return false;
        }
        if (a.equals(b)) {
            return true;
        }
        String shorter = a.length() <= b.length() ? a : b;
        // 过短的非中文缩写（如 en / ja）只做精确匹配，避免命中 french 之类无关词
        if ((isCjk(shorter) || shorter.length() >= 3) && (a.contains(b) || b.contains(a))) {
            return true;
        }
        Set<Integer> groupsA = groupsOf(a);
        if (groupsA.isEmpty()) {
            return false;
        }
        for (Integer group : groupsOf(b)) {
            if (groupsA.contains(group)) {
                return true;
            }
        }
        return false;
    }

    /** 查询串 → 关键词列表（支持中英文逗号 / 顿号 / 分号分隔，表示「包含任一」） */
    public static List<String> queryTerms(String query) {
        List<String> terms = new ArrayList<>();
        if (query == null || query.isBlank()) {
            return terms;
        }
        for (String part : query.split("[,，、;；]")) {
            String item = part.strip();
            if (!item.isEmpty()) {
                terms.add(item);
            }
        }
        return terms;
    }

    /**
     * 任务 / 用户的标签集合是否命中查询串。
     * 语义：<b>包含任一</b> —— 查询串按逗号拆成多个关键词，任意关键词命中任意标签即为真；空查询视为不限。
     */
    public static boolean anyMatches(Collection<String> tags, String query) {
        List<String> terms = queryTerms(query);
        if (terms.isEmpty()) {
            return true;
        }
        if (tags == null || tags.isEmpty()) {
            return false;
        }
        for (String term : terms) {
            for (String tag : tags) {
                if (matches(tag, term)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * 条件标签（wanted）中，有多少个能被候选人的标签（candidateTags）满足。
     * 返回命中的条件标签原文，顺序与 wanted 一致，用于「语言匹配说明」。
     */
    public static List<String> matchedTags(Collection<String> candidateTags, Collection<String> wanted) {
        List<String> matched = new ArrayList<>();
        if (candidateTags == null || candidateTags.isEmpty() || wanted == null || wanted.isEmpty()) {
            return matched;
        }
        for (String condition : wanted) {
            if (condition == null || condition.isBlank()) {
                continue;
            }
            for (String tag : candidateTags) {
                if (matches(tag, condition)) {
                    matched.add(condition);
                    break;
                }
            }
        }
        return matched;
    }

    private static boolean isCjk(String value) {
        return value != null && value.codePoints().anyMatch(cp -> Character.UnicodeScript.of(cp) == Character.UnicodeScript.HAN);
    }

    private static boolean synonymHit(String value, String syn) {
        if (value.equals(syn)) {
            return true;
        }
        if (isCjk(syn)) {
            return syn.length() >= 2 && (value.contains(syn) || (isCjk(value) && syn.contains(value)));
        }
        // 拉丁字母 / 数字：仅精确匹配或「长词被包含」，避免 en 命中 french、chinese 命中 chineseandenglish
        return syn.length() >= 5 && value.contains(syn);
    }

    private static Set<Integer> groupsOf(String normalized) {
        Set<Integer> groups = new LinkedHashSet<>();
        if (normalized.isEmpty()) {
            return groups;
        }
        for (int i = 0; i < SYNONYM_GROUPS.size(); i++) {
            for (String syn : SYNONYM_GROUPS.get(i)) {
                if (synonymHit(normalized, matchKey(syn))) {
                    groups.add(i);
                    break;
                }
            }
        }
        // 「中英双语 / bilingual」同时具备中文与英语沟通能力
        if (groups.contains(GROUP_BILINGUAL)) {
            groups.add(GROUP_ZH);
            groups.add(GROUP_EN);
        }
        return groups;
    }
}