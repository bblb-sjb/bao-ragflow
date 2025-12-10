package com.alibaba.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 搜索结果实体
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SearchResult {
    private String id; // ES 文档 ID
    private String fileMd5; // 文件 MD5
    private Integer chunkId; // 文本块 ID
    private String content; // 文本内容
    private Double score; // 相似度分数
}