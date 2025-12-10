package com.alibaba.model;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * 文件上传实体类
 */
@Data
@Entity
@Table(name = "file_upload")
public class FileUpload {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "file_md5", length = 32, nullable = false)
    private String fileMd5; // 文件 MD5 值，用于唯一标识

    @Column(name = "file_name")
    private String fileName; // 原始文件名

    @Column(name = "total_size")
    private long totalSize; // 文件总大小（字节）

    @Column(name = "status")
    private int status; // 0:上传中, 1:已完成

    @Column(name = "user_id", length = 64, nullable = false)
    private String userId; // 上传用户ID

    @Column(name = "org_tag")
    private String orgTag; // 组织标签

    @Column(name = "is_public")
    private boolean isPublic = false; // 是否公开

    @Column(name = "storage_path")
    private String storagePath; // MinIO 存储路径

    @CreationTimestamp
    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "merged_at")
    private LocalDateTime mergedAt;
}