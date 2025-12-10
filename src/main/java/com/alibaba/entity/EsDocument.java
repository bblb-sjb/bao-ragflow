package com.alibaba.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Elasticsearch 文档实体
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class EsDocument {
    private String id; // ES 文档 ID
    private String fileMd5; // 文件 MD5
    private Integer chunkId; // 文本块 ID
    private String content; // 文本内容
    private float[] vector; // 向量
    private String model; // 使用的模型
    private String userId; // 用户ID
    private String orgTag; // 组织标签
    private boolean isPublic; // 是否公开
}