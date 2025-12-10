package com.alibaba.client;

import com.alibaba.config.AiProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * qwen API 客户端
 * 负责调用 LLM 生成回答
 */
@Service
public class QwenClient {
    private static final Logger logger = LoggerFactory.getLogger(QwenClient.class);

    private final WebClient webClient;
    private final String apiKey;
    private final String model;
    private final AiProperties aiProperties;
    private final ObjectMapper objectMapper;

    public QwenClient(@Value("${qwen.api.url}") String apiUrl,
                      @Value("${qwen.api.key}") String apiKey,
                      @Value("${qwen.api.model}") String model,
                      AiProperties aiProperties) {
        this.apiKey = apiKey;
        this.model = model;
        this.aiProperties = aiProperties;
        this.objectMapper = new ObjectMapper();

        WebClient.Builder builder = WebClient.builder().baseUrl(apiUrl);
        if (apiKey != null && !apiKey.trim().isEmpty()) {
            builder.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey);
        }
        this.webClient = builder.build();
    }

    /**
     * 流式调用 API 生成回答
     *
     * @param userMessage 用户消息
     * @param context 检索到的上下文
     * @param history 对话历史
     * @param onChunk 处理每个数据块的回调
     * @param onError 错误处理回调
     */
    public void streamResponse(String userMessage,
                             String context,
                             List<Map<String, String>> history,
                             Consumer<String> onChunk,
                             Consumer<Throwable> onError) {
        try {
            Map<String, Object> request = buildRequest(userMessage, context, history);

            webClient.post()
                    .uri("/chat/completions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(request)
                    .retrieve()
                    .bodyToFlux(String.class)
                    .subscribe(
                            chunk -> processChunk(chunk, onChunk),
                            onError
                    );
        } catch (Exception e) {
            logger.error("调用 qwen API 失败", e);
            onError.accept(e);
        }
    }

    /**
     * 构建请求体
     */
    private Map<String, Object> buildRequest(String userMessage,
                                           String context,
                                           List<Map<String, String>> history) {
        Map<String, Object> request = new HashMap<>();
        request.put("model", model);
        request.put("messages", buildMessages(userMessage, context, history));
        request.put("stream", true);

        // 生成参数
        AiProperties.Generation gen = aiProperties.getGeneration();
        if (gen.getTemperature() != null) {
            request.put("temperature", gen.getTemperature());
        }
        if (gen.getTopP() != null) {
            request.put("top_p", gen.getTopP());
        }
        if (gen.getMaxTokens() != null) {
            request.put("max_tokens", gen.getMaxTokens());
        }

        return request;
    }

    /**
     * 构建消息列表
     */
    private List<Map<String, String>> buildMessages(String userMessage,
                                                   String context,
                                                   List<Map<String, String>> history) {
        List<Map<String, String>> messages = new ArrayList<>();

        AiProperties.Prompt promptCfg = aiProperties.getPrompt();

        // 1. 构建 system 消息（规则 + 参考信息）
        StringBuilder sysBuilder = new StringBuilder();
        String rules = promptCfg.getRules();
        if (rules != null) {
            sysBuilder.append(rules).append("\n\n");
        }

        String refStart = promptCfg.getRefStart() != null ? 
                promptCfg.getRefStart() : "<<REF>>";
        String refEnd = promptCfg.getRefEnd() != null ? 
                promptCfg.getRefEnd() : "<<END>>";
        
        sysBuilder.append(refStart).append("\n");
        if (context != null && !context.isEmpty()) {
            sysBuilder.append(context);
        } else {
            String noResult = promptCfg.getNoResultText() != null ? 
                    promptCfg.getNoResultText() : "（本轮无检索结果）";
            sysBuilder.append(noResult).append("\n");
        }
        sysBuilder.append(refEnd);

        messages.add(Map.of(
                "role", "system",
                "content", sysBuilder.toString()
        ));

        // 2. 追加历史消息
        if (history != null && !history.isEmpty()) {
            messages.addAll(history);
        }

        // 3. 当前用户问题
        messages.add(Map.of(
                "role", "user",
                "content", userMessage
        ));

        return messages;
    }

    /**
     * 处理流式响应块
     */
    private void processChunk(String chunk, Consumer<String> onChunk) {
        try {
            if ("[DONE]".equals(chunk)) {
                return;
            }

            JsonNode node = objectMapper.readTree(chunk);
            JsonNode choices = node.path("choices");
            if (choices.isArray() && choices.size() > 0) {
                JsonNode delta = choices.get(0).path("delta");
                JsonNode content = delta.path("content");
                if (!content.isMissingNode()) {
                    String text = content.asText();
                    if (text != null && !text.isEmpty()) {
                        onChunk.accept(text);
                    }
                }
            }
        } catch (Exception e) {
            logger.error("处理响应块失败", e);
        }
    }
}