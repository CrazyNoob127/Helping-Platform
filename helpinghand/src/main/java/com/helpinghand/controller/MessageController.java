package com.helpinghand.controller;

import com.helpinghand.common.CurrentUser;
import com.helpinghand.common.Result;
import com.helpinghand.dto.ChatMessageVO;
import com.helpinghand.dto.ConversationVO;
import com.helpinghand.dto.MessageSendRequest;
import com.helpinghand.entity.SysMessage;
import com.helpinghand.service.MessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Tag(name = "消息", description = "会话列表、未读数、标记已读、发送消息")
@RestController
@RequestMapping("/api/message")
@RequiredArgsConstructor
public class MessageController {

    private final MessageService messageService;

    @Operation(summary = "会话列表")
    @GetMapping("/conversations")
    public Result<List<ConversationVO>> conversations(@RequestParam(required = false) String type) {
        return Result.success(messageService.conversations(CurrentUser.get(), type));
    }

    @Operation(summary = "消息列表")
    @GetMapping("/list")
    public Result<List<SysMessage>> list() {
        return Result.success(messageService.listByUser(CurrentUser.get()));
    }

    @Operation(summary = "未读消息数量")
    @GetMapping("/unread-count")
    public Result<Map<String, Object>> unreadCount() {
        return Result.success(messageService.unreadCount(CurrentUser.get()));
    }

    @Operation(summary = "会话标记已读")
    @PutMapping("/{conversationId}/read")
    public Result<Void> read(@PathVariable String conversationId) {
        messageService.markConversationRead(conversationId, CurrentUser.get());
        return Result.success();
    }

    @Operation(summary = "全部标记已读")
    @PutMapping("/read-all")
    public Result<Void> readAll() {
        messageService.markAllRead(CurrentUser.get());
        return Result.success();
    }

    @Operation(summary = "删除会话（仅删除当前用户自己的会话记录）")
    @DeleteMapping("/conversations/{conversationId}")
    public Result<Void> deleteConversation(@PathVariable String conversationId) {
        messageService.deleteConversation(conversationId, CurrentUser.get());
        return Result.success();
    }

    @Operation(summary = "发送消息")
    @PostMapping("/send")
    public Result<ChatMessageVO> send(@RequestBody MessageSendRequest request) {
        return Result.success(messageService.send(request.getConversationId(), request.getContent(), CurrentUser.get()));
    }
}
