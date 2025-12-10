package com.alibaba.model;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * 组织标签实体
 */
@Data
@Entity
@Table(name = "organization_tag")
public class OrganizationTag {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tag_id", unique = true, nullable = false, length = 64)
    private String tagId; // 组织标签ID（唯一标识）

    @Column(name = "tag_name", nullable = false)
    private String tagName; // 组织名称

    @Column(name = "description")
    private String description; // 组织描述

    @Column(name = "created_by", length = 64)
    private String createdBy; // 创建者

    @CreationTimestamp
    @Column(name = "created_at")
    private LocalDateTime createdAt;
}