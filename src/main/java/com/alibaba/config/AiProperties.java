package com.alibaba.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * AI 相关配置
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "ai")
public class AiProperties {
    private Prompt prompt = new Prompt();
    private Generation generation = new Generation();

    @Data
    public static class Prompt {
        private String rules;
        private String refStart;
        private String refEnd;
        private String noResultText;
    }

    @Data
    public static class Generation {
        private Double temperature;
        private Integer maxTokens;
        private Double topP;
    }
}