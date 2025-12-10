package com.alibaba.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 文件处理任务
 * 用于 Kafka 消息传递
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class FileProcessingTask {
    private String fileMd5; // 文件 MD5
    private String filePath; // MinIO 存储路径
    private String fileName; // 文件名
    private String userId; // 用户ID
    private String orgTag; // 组织标签
    private boolean isPublic; // 是否公开
}