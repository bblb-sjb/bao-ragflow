package com.alibaba.repository;

import com.alibaba.model.DocumentVector;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DocumentVectorRepository extends JpaRepository<DocumentVector, Long> {
    List<DocumentVector> findByFileMd5(String fileMd5);
    
    void deleteByFileMd5(String fileMd5);
}