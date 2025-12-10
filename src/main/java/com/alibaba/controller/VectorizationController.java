package com.alibaba.controller;

import com.alibaba.service.VectorizationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 向量化控制器
 */
@RestController
@RequestMapping("/api/v1/vectorize")
public class VectorizationController {

    @Autowired
    private VectorizationService vectorizationService;

    /**
     * 向量化文件
     */
    @PostMapping("/{fileMd5}")
    public ResponseEntity<?> vectorizeFile(
            @PathVariable String fileMd5,
            @RequestParam(value = "orgTag", required = false) String orgTag,
            @RequestParam(value = "isPublic", required = false, defaultValue = "false") boolean isPublic,
            @RequestAttribute("userId") String userId) {
        try {
            vectorizationService.vectorize(fileMd5, userId, orgTag, isPublic);
            
            return ResponseEntity.ok(Map.of(
                    "code", 200,
                    "message", "向量化成功",
                    "data", Map.of("fileMd5", fileMd5)
            ));
        } catch (Exception e) {
            return ResponseEntity.status(500)
                    .body(Map.of("code", 500, "message", "向量化失败: " + e.getMessage()));
        }
    }
}