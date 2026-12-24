package com.helpinghand.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.helpinghand.common.BusinessException;
import com.helpinghand.common.IdGenerator;
import com.helpinghand.common.SupportPrompt;
import com.helpinghand.common.TextWithLanguage;
import com.helpinghand.config.AiServiceProperties;
import com.helpinghand.dto.LidResultVO;
import com.helpinghand.dto.SupportMessageVO;
import com.helpinghand.entity.SupportMessage;
import com.helpinghand.mapper.SupportMessageMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 平台固定客服：历史读写 + 组装「文字（语种）」+ LID 降级 + 上下文裁剪。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CustomerServiceService {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final SupportMessageMapper supportMessageMapper;
    private final LidService lidService;
    private final AiServiceProperties props;

    /** 准备结果：userContent 为组装后的 ``文字（语种）``；langFallback=true 表示 LID 不可用。 */
    public record Prepared(String text, String languageCode, String languageName, String userContent,
                           boolean langFallback, List<SupportPrompt.Turn> messages) {
    }

    public Prepared prepare(String userId, String rawText, String languageCode, String languageName) {
        AiServiceProperties.Ollama cfg = props.getOllama();
        String text = TextWithLanguage.normalize(rawText, cfg.getMaxTextChars());
        if (text == null) {
            throw new BusinessException(400, "support.tooLong");
        }
        if (text.isEmpty()) {
            throw new BusinessException(400, "support.emptyText");
        }
        String code = languageCode == null ? "" : languageCode.trim();
        String name = languageName == null ? "" : languageName.trim();
        boolean fallback = false;
        if (code.isEmpty() && name.isEmpty()) {
            try {
                LidResultVO lid = lidService.recognize(text);
                code = lid.getLanguageCode();
                name = lid.getLanguageName();
            } catch (BusinessException e) {
                // LID 异常（未启动/超时）：不阻塞对话，按无后缀发送，由模型按主要语言回复
                log.warn("客服对话时 LID 不可用，按默认语言继续: {}", e.getMessageKey());
                fallback = true;
                code = "";
                name = "";
            }
        }
        String userContent = TextWithLanguage.format(text, name);
        List<SupportPrompt.Turn> history = new ArrayList<>();
        for (SupportMessage m : recent(cfg.getHistoryTurns() * 2)) {
            history.add(new SupportPrompt.Turn("user".equals(m.getRole()) ? "user" : "assistant", m.getContent()));
        }
        List<SupportPrompt.Turn> trimmed = SupportPrompt.trimHistory(history, cfg.getHistoryTurns(), cfg.getHistoryChars());
        return new Prepared(text, code, name, userContent, fallback, SupportPrompt.buildMessages(trimmed, userContent));
    }

    private List<SupportMessage> recent(int limit) {
        LambdaQueryWrapper<SupportMessage> qw = new LambdaQueryWrapper<SupportMessage>()
                .orderByDesc(SupportMessage::getCreateTime)
                .orderByDesc(SupportMessage::getId)
                .last("LIMIT " + Math.max(1, limit));
        List<SupportMessage> list = supportMessageMapper.selectList(qw);
        Collections.reverse(list);
        return list;
    }

    public List<SupportMessageVO> history(String userId) {
        AiServiceProperties.Ollama cfg = props.getOllama();
        List<SupportMessage> list = supportMessageMapper.selectList(new LambdaQueryWrapper<SupportMessage>()
                .eq(SupportMessage::getUserId, userId)
                .orderByDesc(SupportMessage::getCreateTime)
                .orderByDesc(SupportMessage::getId)
                .last("LIMIT " + Math.max(1, cfg.getHistoryLimit())));
        Collections.reverse(list);
        List<SupportMessageVO> result = new ArrayList<>(list.size());
        for (SupportMessage m : list) {
            result.add(new SupportMessageVO(
                    m.getId(),
                    "user".equals(m.getRole()) ? "user" : "support",
                    m.getContent(),
                    m.getText() == null ? TextWithLanguage.strip(m.getContent()) : m.getText(),
                    m.getLanguageCode() == null ? "" : m.getLanguageCode(),
                    m.getLanguageName() == null ? "" : m.getLanguageName(),
                    m.getCreateTime() == null ? "" : m.getCreateTime().format(TIME)));
        }
        return result;
    }

    public void clear(String userId) {
        supportMessageMapper.delete(new LambdaQueryWrapper<SupportMessage>().eq(SupportMessage::getUserId, userId));
    }

    public String saveUser(String userId, String text, String userContent, String code, String name) {
        SupportMessage m = new SupportMessage();
        m.setId(IdGenerator.supportMessageId());
        m.setUserId(userId);
        m.setRole("user");
        m.setContent(userContent);
        m.setText(text);
        m.setLanguageCode(code);
        m.setLanguageName(name);
        m.setCreateTime(LocalDateTime.now());
        supportMessageMapper.insert(m);
        return m.getId();
    }

    public String saveSupport(String userId, String content) {
        SupportMessage m = new SupportMessage();
        m.setId(IdGenerator.supportMessageId());
        m.setUserId(userId);
        m.setRole("support");
        m.setContent(content);
        m.setText(content);
        m.setLanguageCode("");
        m.setLanguageName("");
        m.setCreateTime(LocalDateTime.now());
        supportMessageMapper.insert(m);
        return m.getId();
    }
}