package com.alibaba.model;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * 文档向量实体类
 * 存储文档解析后的文本块
 */
@Data
@Entity
@Table(name = "document_vector")
public class DocumentVector {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "file_md5", length = 32, nullable = false)
    private String fileMd5; // 文件 MD5

    @Column(name = "chunk_id", nullable = false)
    private Integer chunkId; // 文本块 ID

    @Column(name = "text_content", columnDefinition = "TEXT")
    private String textContent; // 文本内容

    @Column(name = "user_id", length = 64, nullable = false)
    private String userId; // 用户ID

    @Column(name = "org_tag")
    private String orgTag; // 组织标签

    @Column(name = "is_public")
    private boolean isPublic = false; // 是否公开

    @CreationTimestamp
    @Column(name = "created_at")
    private LocalDateTime createdAt;
}