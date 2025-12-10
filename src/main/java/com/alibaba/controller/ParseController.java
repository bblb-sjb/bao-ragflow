package com.alibaba.controller;

import com.alibaba.service.ParseService;
import com.alibaba.service.UploadService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 文档解析控制器
 */
@RestController
@RequestMapping("/api/v1/parse")
public class ParseController {

    @Autowired
    private ParseService parseService;

    @Autowired
    private UploadService uploadService;

    /**
     * 解析文件
     * 从 MinIO 下载文件并解析
     */
    @PostMapping("/{fileMd5}")
    public ResponseEntity<?> parseDocument(
            @PathVariable String fileMd5,
            @RequestParam(value = "orgTag", required = false) String orgTag,
            @RequestParam(value = "isPublic", required = false, defaultValue = "false") boolean isPublic,
            @RequestAttribute("userId") String userId) {
        try {
            // 1. 获取文件信息
            var fileInfo = uploadService.getFileInfo(fileMd5);
            
            // 2. 验证文件所有权（简化版）
            if (!fileInfo.getUserId().equals(userId)) {
                return ResponseEntity.status(403)
                        .body(Map.of("code", 403, "message", "无权解析此文件"));
            }

            // 3. 从 MinIO 下载文件
            var inputStream = uploadService.downloadFile(fileMd5);

            // 4. 解析文件
            parseService.parseAndSave(
                    fileMd5, 
                    inputStream, 
                    userId, 
                    orgTag != null ? orgTag : fileInfo.getOrgTag(),
                    isPublic
            );

            // 5. 获取解析结果
            var chunks = parseService.getChunksByFileMd5(fileMd5);

            return ResponseEntity.ok(Map.of(
                    "code", 200,
                    "message", "文档解析成功",
                    "data", Map.of(
                            "fileMd5", fileMd5,
                            "chunkCount", chunks.size()
                    )
            ));
        } catch (Exception e) {
            return ResponseEntity.status(500)
                    .body(Map.of("code", 500, "message", "文档解析失败: " + e.getMessage()));
        }
    }

    /**
     * 获取文件的文本块列表
     */
    @GetMapping("/{fileMd5}/chunks")
    public ResponseEntity<?> getChunks(
            @PathVariable String fileMd5,
            @RequestAttribute("userId") String userId) {
        try {
            var chunks = parseService.getChunksByFileMd5(fileMd5);
            
            // 验证权限（简化版）
            if (!chunks.isEmpty() && !chunks.get(0).getUserId().equals(userId)) {
                return ResponseEntity.status(403)
                        .body(Map.of("code", 403, "message", "无权访问此文件"));
            }

            return ResponseEntity.ok(Map.of(
                    "code", 200,
                    "data", chunks
            ));
        } catch (Exception e) {
            return ResponseEntity.status(500)
                    .body(Map.of("code", 500, "message", "获取文本块失败: " + e.getMessage()));
        }
    }
}