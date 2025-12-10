package com.alibaba.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 文本块实体（用于向量化）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TextChunk {
    private Integer chunkId;
    private String content;
}