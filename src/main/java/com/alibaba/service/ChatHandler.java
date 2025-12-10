package com.alibaba.service;

import com.alibaba.client.QwenClient;
import com.alibaba.entity.SearchResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * 聊天处理服务
 * 负责处理 RAG 对话流程
 */
@Service
public class ChatHandler {
    private static final Logger logger = LoggerFactory.getLogger(ChatHandler.class);

    private final Map<String, StringBuilder> responseBuilders = new ConcurrentHashMap<>();
    private final Map<String, CompletableFuture<String>> responseFutures = new ConcurrentHashMap<>();

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private HybridSearchService hybridSearchService;

    @Autowired
    private QwenClient qwenClient;

    @Autowired
    private ConversationService conversationService;

    /**
     * 处理用户消息
     *
     * @param userMessage 用户消息
     * @param userId 用户ID
     * @param onChunk 处理每个响应块的回调
     * @param onError 错误处理回调
     */
    public void processMessage(String userMessage,
                             String userId,
                             Consumer<String> onChunk,
                             Consumer<Throwable> onError) {
        try {
            logger.info("开始处理消息，用户ID: {}, 消息: {}", userId, userMessage);

            // 1. 执行混合搜索
            List<SearchResult> searchResults = hybridSearchService.hybridSearch(userMessage, userId, 5);
            logger.debug("搜索结果数量: {}", searchResults.size());

            // 1.1 只使用相关性分数高于阈值的文档
            List<SearchResult> filteredResults = filterByScore(searchResults, 0.5);

            // 2. 构建上下文
            String context = buildContext(filteredResults);
            logger.debug("上下文长度: {}", context.length());

            // 3. 获取对话历史（简化版，后续可以优化）
            List<Map<String, String>> history = getConversationHistory(userId);

            // 4. 调用 qwen API 并处理流式响应
            qwenClient.streamResponse(
                    userMessage,
                    context,
                    history,
                    onChunk,
                    onError
            );

            logger.info("消息处理完成，用户ID: {}", userId);
        } catch (Exception e) {
            logger.error("处理消息失败", e);
            onError.accept(e);
        }
    }

    /**
     * 处理用户消息（WebSocket 版本）
     */
    public void processMessage(String userId, String userMessage, WebSocketSession session) {
        try {
            logger.info("开始处理消息，用户ID: {}, 会话ID: {}", userId, session.getId());

            // 1. 获取或创建会话 ID
            String conversationId = conversationService.getOrCreateConversationId(userId);
            logger.info("会话ID: {}, 用户ID: {}", conversationId, userId);

            // 2. 为当前会话创建响应构建器（用于累积完整响应）
            responseBuilders.put(session.getId(), new StringBuilder());
            CompletableFuture<String> responseFuture = new CompletableFuture<>();
            responseFutures.put(session.getId(), responseFuture);

            // 3. 获取对话历史
            List<Map<String, String>> history = conversationService.getConversationHistory(conversationId);
            logger.debug("获取到 {} 条历史对话", history.size());

            // 4. 执行混合搜索
            List<SearchResult> searchResults = hybridSearchService.hybridSearch(userMessage, userId, 5);
            logger.debug("搜索结果数量: {}", searchResults.size());

            // 4.1 只使用相关性分数高于阈值的文档
            List<SearchResult> filteredResults = filterByScore(searchResults, 0.5);

            // 5. 构建上下文
            String context = buildContext(filteredResults);

            // 6. 调用 qwen API 并处理流式响应
            logger.info("调用qwen API生成回复");
            qwenClient.streamResponse(
                    userMessage,
                    context,
                    history,
                    chunk -> {
                        // 累积响应内容到会话的响应构建器
                        StringBuilder responseBuilder = responseBuilders.get(session.getId());
                        if (responseBuilder != null) {
                            responseBuilder.append(chunk);
                        }
                        // 实时发送块到客户端
                        sendResponseChunk(session, chunk);
                    },
                    error -> {
                        // 处理错误
                        handleError(session, error);
                        sendCompletionNotification(session);
                        responseFuture.completeExceptionally(error);
                        // 清理会话响应构建器
                        responseBuilders.remove(session.getId());
                        responseFutures.remove(session.getId());
                    }
            );

            // 7. 启动后台任务检测响应完成并保存对话历史
            new Thread(() -> {
                try {
                    // 等待3秒，让API有时间开始响应
                    Thread.sleep(3000);

                    StringBuilder responseBuilder = responseBuilders.get(session.getId());
                    if (responseBuilder != null) {
                        // 检测响应是否完成（2秒内没有新内容）
                        int lastLength = responseBuilder.length();
                        Thread.sleep(2000);

                        if (responseBuilder.length() == lastLength) {
                            // 响应已完成，保存完整对话内容
                            String completeResponse = responseBuilder.toString();
                            responseFuture.complete(completeResponse);
                            logger.info("qwen响应已完成，长度: {}", completeResponse.length());

                            // 发送响应完成通知
                            sendCompletionNotification(session);

                            // 保存完整的对话内容到 Redis
                            conversationService.updateConversationHistory(
                                    conversationId,
                                    userMessage,
                                    completeResponse
                            );
                            logger.info("对话历史已保存，会话ID: {}", conversationId);

                            // 清理会话响应构建器
                            responseBuilders.remove(session.getId());
                            responseFutures.remove(session.getId());
                            logger.info("消息处理完成，用户ID: {}", userId);
                        } else {
                            // 仍有新内容，继续等待（最多25秒）
                            for (int i = 0; i < 5; i++) {
                                Thread.sleep(5000);
                                if (responseBuilder != null) {
                                    lastLength = responseBuilder.length();
                                    Thread.sleep(2000);
                                    if (responseBuilder.length() == lastLength) {
                                        // 响应完成，保存对话
                                        String completeResponse = responseBuilder.toString();
                                        conversationService.updateConversationHistory(
                                                conversationId,
                                                userMessage,
                                                completeResponse
                                        );
                                        responseBuilders.remove(session.getId());
                                        responseFutures.remove(session.getId());
                                        return;
                                    }
                                }
                            }
                        }
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    logger.error("检测响应完成时被中断", e);
                } catch (Exception e) {
                    logger.error("保存对话历史失败", e);
                }
            }).start();

        } catch (Exception e) {
            logger.error("处理消息失败", e);
            handleError(session, e);
        }
    }

    /**
     * 发送响应块
     */
    private void sendResponseChunk(WebSocketSession session, String chunk) {
        try {
            Map<String, String> response = Map.of("type", "chunk", "content", chunk);
            session.sendMessage(new TextMessage(objectMapper.writeValueAsString(response)));
        } catch (IOException e) {
            logger.error("发送响应块失败", e);
        }
    }

    /**
     * 发送完成通知
     */
    private void sendCompletionNotification(WebSocketSession session) {
        try {
            Map<String, String> response = Map.of("type", "done");
            session.sendMessage(new TextMessage(objectMapper.writeValueAsString(response)));
        } catch (IOException e) {
            logger.error("发送完成通知失败", e);
        }
    }

    /**
     * 处理错误
     */
    private void handleError(WebSocketSession session, Throwable error) {
        try {
            Map<String, String> response = Map.of(
                    "type", "error",
                    "message", "处理失败: " + error.getMessage()
            );
            session.sendMessage(new TextMessage(objectMapper.writeValueAsString(response)));
        } catch (IOException e) {
            logger.error("发送错误消息失败", e);
        }
    }

    /**
     * 只使用相关性分数高于阈值的文档
     * @param results
     * @param threshold
     * @return
     */
    private List<SearchResult> filterByScore(List<SearchResult> results, double threshold) {
        return results.stream()
                .filter(result -> result.getScore() >= threshold)
                .collect(Collectors.toList());
    }

    /**
     * 构建上下文
     * 将检索结果格式化为上下文字符串
     */
    private String buildContext(List<SearchResult> searchResults) {
        if (searchResults == null || searchResults.isEmpty()) {
            return "";
        }

        StringBuilder context = new StringBuilder();
        for (int i = 0; i < searchResults.size(); i++) {
            SearchResult result = searchResults.get(i);
            context.append("【来源").append(i + 1).append("】\n");
            context.append(result.getContent()).append("\n\n");
        }

        return context.toString();
    }

    /**
     * 获取对话历史
     */
    private List<Map<String, String>> getConversationHistory(String userId) {
        String conversationId = conversationService.getOrCreateConversationId(userId);
        return conversationService.getConversationHistory(conversationId);
    }
}