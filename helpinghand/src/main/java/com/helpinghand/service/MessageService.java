package com.helpinghand.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.helpinghand.common.BusinessException;
import com.helpinghand.common.CurrentUser;
import com.helpinghand.common.IdGenerator;
import com.helpinghand.dto.ChatMessageVO;
import com.helpinghand.dto.ConversationVO;
import com.helpinghand.entity.SysMessage;
import com.helpinghand.mapper.SysMessageMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 消息模块：会话列表、未读数、标记已读、发送消息。
 */
@Service
@RequiredArgsConstructor
public class MessageService {

    private static final DateTimeFormatter HOUR_MINUTE = DateTimeFormatter.ofPattern("HH:mm");

    private final SysMessageMapper messageMapper;

    public List<ConversationVO> conversations(String userId, String type) {
        List<SysMessage> messages = messageMapper.selectList(new LambdaQueryWrapper<SysMessage>()
                .eq(SysMessage::getUserId, userId)
                .orderByAsc(SysMessage::getCreateTime));
        Map<String, List<SysMessage>> grouped = new LinkedHashMap<>();
        for (SysMessage message : messages) {
            grouped.computeIfAbsent(message.getConversationId(), key -> new ArrayList<>()).add(message);
        }

        List<ConversationVO> conversations = new ArrayList<>();
        Map<String, LocalDateTime> latestTimes = new LinkedHashMap<>();
        for (Map.Entry<String, List<SysMessage>> entry : grouped.entrySet()) {
            List<SysMessage> list = entry.getValue();
            SysMessage latest = list.get(list.size() - 1);
            if (type != null && !type.isBlank() && !"all".equals(type) && !type.equals(latest.getType())) {
                continue;
            }
            latestTimes.put(entry.getKey(), latest.getCreateTime());
            ConversationVO vo = new ConversationVO();
            vo.setId(entry.getKey());
            vo.setName(latest.getName());
            vo.setAvatar(latest.getAvatar());
            vo.setType(latest.getType());
            vo.setTaskTitle(latest.getTaskTitle());
            vo.setUpdatedAt(latest.getTimeLabel());
            vo.setUnread((int) list.stream()
                    .filter(m -> "in".equals(m.getDirection()) && Integer.valueOf(0).equals(m.getIsRead()))
                    .count());
            vo.setMessages(list.stream().map(this::toChatMessage).toList());
            conversations.add(vo);
        }
        conversations.sort(Comparator.comparing(
                (ConversationVO c) -> latestTimes.get(c.getId()),
                Comparator.nullsLast(Comparator.reverseOrder())));
        return conversations;
    }

    public Map<String, Object> unreadCount(String userId) {
        List<SysMessage> unread = messageMapper.selectList(new LambdaQueryWrapper<SysMessage>()
                .eq(SysMessage::getUserId, userId)
                .eq(SysMessage::getDirection, "in")
                .eq(SysMessage::getIsRead, 0));
        long task = unread.stream().filter(m -> "task".equals(m.getType())).count();
        long system = unread.stream().filter(m -> !"task".equals(m.getType())).count();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", unread.size());
        result.put("task", task);
        result.put("system", system);
        return result;
    }

    @Transactional
    public void markConversationRead(String conversationId, String userId) {
        messageMapper.update(null, new LambdaUpdateWrapper<SysMessage>()
                .eq(SysMessage::getConversationId, conversationId)
                .eq(SysMessage::getUserId, userId)
                .eq(SysMessage::getDirection, "in")
                .set(SysMessage::getIsRead, 1));
    }

    @Transactional
    public void markAllRead(String userId) {
        messageMapper.update(null, new LambdaUpdateWrapper<SysMessage>()
                .eq(SysMessage::getUserId, userId)
                .eq(SysMessage::getDirection, "in")
                .set(SysMessage::getIsRead, 1));
    }

    /**
     * 删除会话：只清理当前用户名下的消息记录，不影响会话中其他用户自己的副本。
     * 会话不存在或不属于当前用户时返回 404（message.conversationNotFound）。
     */
    @Transactional
    public void deleteConversation(String conversationId, String userId) {
        int removed = messageMapper.delete(new LambdaQueryWrapper<SysMessage>()
                .eq(SysMessage::getConversationId, conversationId)
                .eq(SysMessage::getUserId, userId));
        if (removed == 0) {
            throw new BusinessException(404, "message.conversationNotFound");
        }
    }

    @Transactional
    public ChatMessageVO send(String conversationId, String content, String userId) {
        if (content == null || content.isBlank()) {
            throw new BusinessException("message.contentRequired");
        }
        List<SysMessage> list = messageMapper.selectList(new LambdaQueryWrapper<SysMessage>()
                .eq(SysMessage::getConversationId, conversationId)
                .eq(SysMessage::getUserId, userId)
                .orderByDesc(SysMessage::getSortNo));
        if (list.isEmpty()) {
            throw new BusinessException(404, "message.conversationNotFound");
        }
        SysMessage latest = list.get(0);
        if ("system".equals(latest.getType())) {
            throw new BusinessException("message.systemNoReply");
        }
        LocalDateTime now = LocalDateTime.now();
        SysMessage message = new SysMessage();
        message.setId(IdGenerator.messageId());
        message.setConversationId(conversationId);
        message.setUserId(userId);
        message.setName(latest.getName());
        message.setAvatar(latest.getAvatar());
        message.setType(latest.getType());
        message.setTaskTitle(latest.getTaskTitle());
        message.setContent(content.trim());
        message.setDirection("out");
        message.setIsRead(1);
        message.setTimeLabel(now.format(HOUR_MINUTE));
        message.setCreateTime(now);
        message.setSortNo((latest.getSortNo() == null ? 0 : latest.getSortNo()) + 1);
        messageMapper.insert(message);
        return toChatMessage(message);
    }

    public List<SysMessage> listByUser(String userId) {
        return messageMapper.selectList(new LambdaQueryWrapper<SysMessage>()
                .eq(SysMessage::getUserId, userId)
                .orderByDesc(SysMessage::getCreateTime));
    }

    private ChatMessageVO toChatMessage(SysMessage message) {
        return new ChatMessageVO(
                message.getId(),
                "out".equals(message.getDirection()) ? "me" : "other",
                message.getContent(),
                message.getTimeLabel()
        );
    }
}
