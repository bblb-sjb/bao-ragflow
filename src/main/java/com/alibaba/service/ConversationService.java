package com.alibaba.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 对话服务
 * 管理对话历史
 */
@Service
public class ConversationService {
    private static final Logger logger = LoggerFactory.getLogger(ChatHandler.class);

    private static final String CONVERSATION_PREFIX = "conversation:";
    private static final String CURRENT_CONVERSATION_PREFIX = "user:current_conversation:";

    @Autowired
    private RedisTemplate<String, String> redisTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    /**
     * 获取或创建对话ID
     */
    public String getOrCreateConversationId(String userId) {
        String key = CURRENT_CONVERSATION_PREFIX + userId;
        String conversationId = redisTemplate.opsForValue().get(key);
        
        if (conversationId == null || conversationId.isEmpty()) {
            conversationId = UUID.randomUUID().toString();
            redisTemplate.opsForValue().set(key, conversationId, Duration.ofDays(7));
        }
        
        return conversationId;
    }

    /**
     * 获取对话历史
     */
    public List<Map<String, String>> getConversationHistory(String conversationId) {
        try {
            String key = CONVERSATION_PREFIX + conversationId;
            String historyJson = redisTemplate.opsForValue().get(key);
            
            if (historyJson == null || historyJson.isEmpty()) {
                return new ArrayList<>();
            }
            
            return objectMapper.readValue(
                    historyJson,
                    new TypeReference<List<Map<String, String>>>() {}
            );
        } catch (Exception e) {
            logger.error("获取对话历史失败", e);
            return new ArrayList<>();
        }
    }

    /**
     * 更新对话历史
     */
    public void updateConversationHistory(String conversationId,
                                         String userMessage,
                                         String assistantMessage) {
        try {
            List<Map<String, String>> history = getConversationHistory(conversationId);
            
            // 添加新的对话
            history.add(Map.of("role", "user", "content", userMessage));
            history.add(Map.of("role", "assistant", "content", assistantMessage));
            
            // 限制历史长度（保留最近 10 轮对话）
            if (history.size() > 20) { // 10 轮 = 20 条消息
                history = history.subList(history.size() - 20, history.size());
            }
            
            // 保存到 Redis
            String key = CONVERSATION_PREFIX + conversationId;
            String historyJson = objectMapper.writeValueAsString(history);
            redisTemplate.opsForValue().set(key, historyJson, Duration.ofDays(7));
        } catch (Exception e) {
            logger.error("更新对话历史失败", e);
        }
    }
}