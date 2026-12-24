package com.helpinghand.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.helpinghand.common.BusinessException;
import com.helpinghand.common.CurrentUser;
import com.helpinghand.common.Result;
import com.helpinghand.dto.SupportChatRequest;
import com.helpinghand.dto.SupportMessageVO;
import com.helpinghand.service.CustomerServiceService;
import com.helpinghand.service.OllamaChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 平台固定客服：SSE 流式对话 + 历史 + 清空。
 * <p>
 * SSE 事件：meta → status → delta* → done；异常时为 error（含 code / messageKey）。
 */
@Slf4j
@Tag(name = "平台客服", description = "固定客服会话：SSE 流式对话、历史、清空")
@RestController
@RequestMapping("/api/customer-service")
@RequiredArgsConstructor
public class CustomerServiceController {

    private final CustomerServiceService customerServiceService;
    private final OllamaChatService ollamaChatService;
    private final ObjectMapper objectMapper;

    @Operation(summary = "历史消息")
    @GetMapping("/history")
    public Result<List<SupportMessageVO>> history() {
        return Result.success(customerServiceService.history(CurrentUser.get()));
    }

    @Operation(summary = "清空会话")
    @DeleteMapping("/history")
    public Result<Void> clear() {
        customerServiceService.clear(CurrentUser.get());
        return Result.success();
    }

    @Operation(summary = "流式对话（SSE：meta/status/delta/done/error）")
    @PostMapping(value = "/chat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<StreamingResponseBody> chat(@RequestBody(required = false) SupportChatRequest request) {
        String userId = CurrentUser.get();
        String rawText = request == null ? null : request.getText();
        String langCode = request == null ? null : request.getLanguageCode();
        String langName = request == null ? null : request.getLanguageName();

        // 同步完成校验、LID 与上下文组装：失败时仍走普通 JSON 错误体（GlobalExceptionHandler）
        CustomerServiceService.Prepared prepared = customerServiceService.prepare(userId, rawText, langCode, langName);

        StreamingResponseBody body = out -> {
            SseWriter writer = new SseWriter(out, objectMapper);
            String userMessageId = null;
            boolean saved = false;
            try {
                Map<String, Object> meta = new LinkedHashMap<>();
                meta.put("userContent", prepared.userContent());
                meta.put("text", prepared.text());
                meta.put("languageCode", prepared.languageCode());
                meta.put("languageName", prepared.languageName());
                meta.put("languageFallback", prepared.langFallback());
                writer.event("meta", meta);

                Map<String, Object> status = new LinkedHashMap<>();
                status.put("stage", "thinking");
                writer.event("status", status);

                StringBuilder full = new StringBuilder();
                OllamaChatService.StreamResult result;
                try {
                    result = ollamaChatService.stream(prepared.messages(), piece -> {
                        full.append(piece);
                        try {
                            Map<String, Object> delta = new LinkedHashMap<>();
                            delta.put("content", piece);
                            writer.event("delta", delta);
                        } catch (IOException e) {
                            throw new UncheckedIOException(e);
                        }
                    });
                } catch (OllamaChatService.ClientAbortedException aborted) {
                    // 用户点击“停止生成”：保留已生成内容
                    String partial = full.toString();
                    if (!partial.isBlank()) {
                        userMessageId = customerServiceService.saveUser(userId, prepared.text(), prepared.userContent(),
                                prepared.languageCode(), prepared.languageName());
                        String supportId = customerServiceService.saveSupport(userId, partial);
                        saved = true;
                        log.info("客服回复被用户停止，已保存部分内容 {} 字，supportId={}", partial.length(), supportId);
                    }
                    return;
                }

                String reply = result.content();
                if (reply.isBlank()) {
                    BusinessException empty = new BusinessException(502, "support.emptyReply");
                    writeError(writer, empty);
                    return;
                }
                if (userMessageId == null) {
                    userMessageId = customerServiceService.saveUser(userId, prepared.text(), prepared.userContent(),
                            prepared.languageCode(), prepared.languageName());
                }
                String supportId = customerServiceService.saveSupport(userId, reply);
                saved = true;

                Map<String, Object> done = new LinkedHashMap<>();
                done.put("userMessageId", userMessageId);
                done.put("messageId", supportId);
                done.put("content", reply);
                done.put("complete", result.complete());
                writer.event("done", done);
            } catch (BusinessException e) {
                try {
                    writeError(writer, e);
                } catch (IOException ignored) {
                    // 客户端已断开
                }
            } catch (IOException e) {
                log.info("客服 SSE 写出中断（客户端可能已断开）: {}", e.toString());
            } catch (Exception e) {
                log.error("客服对话异常", e);
                try {
                    writeError(writer, new BusinessException(500, "error.server"));
                } catch (IOException ignored) {
                    // 客户端已断开
                }
            } finally {
                if (!saved) {
                    log.debug("客服本轮未保存: userId={}, userMessageId={}", userId, userMessageId);
                }
            }
        };

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(new MediaType("text", "event-stream", StandardCharsets.UTF_8));
        headers.setCacheControl("no-cache");
        headers.set("X-Accel-Buffering", "no");
        headers.setConnection("keep-alive");
        return ResponseEntity.ok().headers(headers).body(body);
    }

    private void writeError(SseWriter writer, BusinessException e) throws IOException {
        Map<String, Object> error = new LinkedHashMap<>();
        error.put("code", e.getCode());
        error.put("messageKey", e.getMessageKey());
        error.put("message", e.getMessage());
        writer.event("error", error);
    }

    /** 最小 SSE 写出器：每条事件写完立即 flush，保证逐字到达浏览器。 */
    private static final class SseWriter {
        private final OutputStream out;
        private final ObjectMapper mapper;

        SseWriter(OutputStream out, ObjectMapper mapper) {
            this.out = out;
            this.mapper = mapper;
        }

        synchronized void event(String name, Object data) throws IOException {
            String json = mapper.writeValueAsString(data);
            String frame = "event: " + name + "\n" + "data: " + json + "\n\n";
            out.write(frame.getBytes(StandardCharsets.UTF_8));
            out.flush();
        }
    }
}