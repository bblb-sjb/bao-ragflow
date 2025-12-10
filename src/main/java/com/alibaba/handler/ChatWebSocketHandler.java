package com.alibaba.handler;

import com.alibaba.service.ChatHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WebSocket 处理器
 * 处理实时聊天消息
 */
@Component
public class ChatWebSocketHandler extends TextWebSocketHandler {
    private static final Logger logger = LoggerFactory.getLogger(ChatWebSocketHandler.class);

    @Autowired
    private ChatHandler chatHandler;

    private final ObjectMapper objectMapper = new ObjectMapper();

    // 存储会话信息
    private final Map<String, String> sessionUserMap = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        logger.info("WebSocket 连接建立，会话ID: {}", session.getId());
        // 可以从 session 中获取用户信息（如果通过认证）
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        try {
            logger.info("收到消息，会话ID: {}, 消息: {}", session.getId(), message.getPayload());

            // 1. 解析消息
            Map<String, Object> request = objectMapper.readValue(
                    message.getPayload(),
                    Map.class
            );
            Object messageObj = request.get("message");
            String userMessage = messageObj instanceof String ? (String) messageObj :
                    (messageObj != null ? messageObj.toString() : null);
            if (userMessage != null) {
                userMessage = userMessage.trim();
            }
            Object userIdObj = request.get("userId"); // 简化版，实际应该从认证中获取
            String userId = userIdObj instanceof String ? (String) userIdObj :
                    (userIdObj != null ? userIdObj.toString() : null);

            if (userMessage == null || userMessage.isEmpty()) {
                sendError(session, "消息不能为空");
                return;
            }
            if (userId == null || userId.isEmpty()) {
                sendError(session, "用户信息缺失");
                return;
            }

            // 存储用户ID
            sessionUserMap.put(session.getId(), userId);

            // 2. 处理消息并流式返回
            chatHandler.processMessage(userId, userMessage, session);
        } catch (Exception e) {
            logger.error("处理消息失败", e);
            sendError(session, "处理失败: " + e.getMessage());
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        logger.info("WebSocket 连接关闭，会话ID: {}, 状态: {}", session.getId(), status);
        sessionUserMap.remove(session.getId());
    }

    /**
     * 发送错误消息
     */
    private void sendError(WebSocketSession session, String error) throws IOException {
        Map<String, String> response = Map.of(
                "type", "error",
                "message", error
        );
        session.sendMessage(new TextMessage(objectMapper.writeValueAsString(response)));
    }
}