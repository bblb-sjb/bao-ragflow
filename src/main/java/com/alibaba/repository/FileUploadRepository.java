package com.alibaba.repository;

import com.alibaba.model.FileUpload;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FileUploadRepository extends JpaRepository<FileUpload, Long> {
    Optional<FileUpload> findByFileMd5(String fileMd5);
    
    Optional<FileUpload> findByFileMd5AndUserId(String fileMd5, String userId);
}