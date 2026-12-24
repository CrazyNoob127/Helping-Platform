package com.helpinghand.common;

import java.util.ArrayList;
import java.util.List;

/**
 * 平台客服系统提示与历史裁剪（与 ai_service/ollama_service/prompt_builder.py 保持一致）。
 */
public final class SupportPrompt {

    public static final String SYSTEM = """
            你是「搭把手」社区互助平台的官方客服。平台功能包括：发布悬赏、任务大厅、智能匹配、我的任务、消息沟通、互评、个人资料。
            请遵守：
            1. 用户每条消息末尾的全角括号标注了该消息的语种（如（中文）、（English））。必须使用括号中的语种回复；括号缺失或为（未识别）时，使用用户正文的主要语言回复。
            2. 专业、简洁：最多 4 句或 120 字，直接给出步骤或下一步该去哪里操作。
            3. 只回答与「搭把手」平台使用相关的问题；无关问题礼貌说明，并引导回平台功能。
            4. 不索要密码、验证码、身份证、银行卡；不承诺平台不存在的功能；不编造规则、时限或金额。
            5. 不使用 Markdown 标题和表格，可以用简短编号列表。
            """;

    private SupportPrompt() {
    }

    /** 一条对话消息（role = user / assistant / system）。 */
    public record Turn(String role, String content) {
    }

    /**
     * 保留最近 maxTurns 轮完整问答，且总字符数不超过 maxChars；超预算丢弃更早轮次。
     */
    public static List<Turn> trimHistory(List<Turn> history, int maxTurns, int maxChars) {
        List<Turn> kept = new ArrayList<>();
        if (history == null || history.isEmpty() || maxTurns <= 0) {
            return kept;
        }
        List<List<Turn>> pairs = new ArrayList<>();
        for (int i = 0; i + 1 < history.size(); i += 2) {
            Turn q = history.get(i);
            Turn a = history.get(i + 1);
            if ("user".equals(q.role()) && "assistant".equals(a.role())) {
                pairs.add(List.of(q, a));
            }
        }
        int used = 0;
        List<List<Turn>> picked = new ArrayList<>();
        for (int i = pairs.size() - 1; i >= 0; i--) {
            List<Turn> pair = pairs.get(i);
            int size = pair.get(0).content().length() + pair.get(1).content().length();
            if (picked.size() >= maxTurns || used + size > maxChars) {
                break;
            }
            picked.add(0, pair);
            used += size;
        }
        for (List<Turn> pair : picked) {
            kept.addAll(pair);
        }
        return kept;
    }

    /** 系统提示 + 历史 + 本轮 ``文字（语种）``。 */
    public static List<Turn> buildMessages(List<Turn> history, String userContent) {
        List<Turn> messages = new ArrayList<>();
        messages.add(new Turn("system", SYSTEM));
        if (history != null) {
            messages.addAll(history);
        }
        messages.add(new Turn("user", userContent));
        return messages;
    }
}