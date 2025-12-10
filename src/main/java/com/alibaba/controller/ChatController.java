package com.alibaba.controller;

import com.alibaba.service.ChatHandler;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * 聊天控制器
 * 处理 RAG 对话请求
 */
@RestController
@RequestMapping("/api/v1/chat")
public class ChatController {

    @Autowired
    private ChatHandler chatHandler;

    /**
     * 发送消息（同步版本，简化实现）
     * 注意：实际应该使用 WebSocket 实现流式响应
     */
    @PostMapping("/message")
    public ResponseEntity<?> sendMessage(
            @RequestBody Map<String, String> request,
            @RequestAttribute("userId") String userId) {
        try {
            String userMessage = request.get("message");
            if (userMessage == null || userMessage.isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(Map.of("code", 400, "message", "消息不能为空"));
            }

            // 使用 CompletableFuture 收集响应
            CompletableFuture<String> responseFuture = new CompletableFuture<>();
            StringBuilder responseBuilder = new StringBuilder();

            chatHandler.processMessage(
                    userMessage,
                    userId,
                    chunk -> {
                        // 累积响应块
                        responseBuilder.append(chunk);
                    },
                    error -> {
                        responseFuture.completeExceptionally(error);
                    }
            );

            // 等待响应完成（简化版，实际应该使用 WebSocket）
            // 这里只是演示，实际应该使用异步方式
            Thread.sleep(5000); // 等待5秒（实际应该等待流式响应完成）

            String response = responseBuilder.toString();
            if (response.isEmpty()) {
                response = "抱歉，未能生成回答。";
            }

            return ResponseEntity.ok(Map.of(
                    "code", 200,
                    "message", "成功",
                    "data", Map.of(
                            "response", response
                    )
            ));
        } catch (Exception e) {
            return ResponseEntity.status(500)
                    .body(Map.of("code", 500, "message", "处理失败: " + e.getMessage()));
        }
    }
}