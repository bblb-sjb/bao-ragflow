package com.alibaba.controller;

import com.alibaba.model.FileUpload;
import com.alibaba.service.FileTypeValidationService;
import com.alibaba.service.UploadService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.Map;

/**
 * 文件上传控制器
 */
@RestController
@RequestMapping("/api/v1/upload")
public class UploadController {

    @Autowired
    private UploadService uploadService;

    @Autowired
    private FileTypeValidationService fileTypeValidationService;

    /**
     * 上传文件
     */
    @PostMapping
    public ResponseEntity<?> uploadFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "orgTag", required = false) String orgTag,
            @RequestParam(value = "isPublic", required = false, defaultValue = "false") boolean isPublic,
            @RequestAttribute("userId") String userId) {

        // 文件类型验证
        if (!fileTypeValidationService.isSupportedFileType(file.getOriginalFilename())) {
            return ResponseEntity.badRequest()
                    .body(Map.of("code", 400, "message", "不支持的文件类型"));
        }

        try {
            if (file.isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(Map.of("code", 400, "message", "文件不能为空"));
            }

            String fileMd5 = uploadService.uploadFile(file, userId, orgTag, isPublic);

            FileUpload fileInfo = uploadService.getFileInfo(fileMd5);
            String storagePath = fileInfo.getStoragePath();

            // 发送处理任务到 Kafka
            uploadService.sendProcessingTask(
                    fileMd5,
                    storagePath,
                    file.getOriginalFilename(),
                    userId,
                    orgTag,
                    isPublic
            );

            return ResponseEntity.ok(Map.of(
                    "code", 200,
                    "message", "文件上传成功",
                    "data", Map.of(
                            "fileMd5", fileMd5,
                            "fileName", file.getOriginalFilename(),
                            "fileSize", file.getSize()
                    )
            ));
        } catch (Exception e) {
            return ResponseEntity.status(500)
                    .body(Map.of("code", 500, "message", "文件上传失败: " + e.getMessage()));
        }
    }

    /**
     * 下载文件
     */
    @GetMapping("/download/{fileMd5}")
    public ResponseEntity<InputStreamResource> downloadFile(@PathVariable String fileMd5) {
        try {
            FileUpload fileInfo = uploadService.getFileInfo(fileMd5);
            InputStream inputStream = uploadService.downloadFile(fileMd5);

            InputStreamResource resource = new InputStreamResource(inputStream);

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, 
                            "attachment; filename=\"" + fileInfo.getFileName() + "\"")
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .body(resource);
        } catch (Exception e) {
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * 获取文件信息
     */
    @GetMapping("/info/{fileMd5}")
    public ResponseEntity<?> getFileInfo(@PathVariable String fileMd5) {
        try {
            FileUpload fileInfo = uploadService.getFileInfo(fileMd5);
            return ResponseEntity.ok(Map.of(
                    "code", 200,
                    "data", Map.of(
                            "fileMd5", fileInfo.getFileMd5(),
                            "fileName", fileInfo.getFileName(),
                            "fileSize", fileInfo.getTotalSize(),
                            "status", fileInfo.getStatus()
                    )
            ));
        } catch (Exception e) {
            return ResponseEntity.status(404)
                    .body(Map.of("code", 404, "message", "文件不存在"));
        }
    }

    /**
     * 删除文件
     */
    @DeleteMapping("/{fileMd5}")
    public ResponseEntity<?> deleteFile(
            @PathVariable String fileMd5,
            @RequestAttribute("userId") String userId) {
        try {
            // 验证文件所有权（简化版，后续可以优化）
            FileUpload fileInfo = uploadService.getFileInfo(fileMd5);
            if (!fileInfo.getUserId().equals(userId)) {
                return ResponseEntity.status(403)
                        .body(Map.of("code", 403, "message", "无权删除此文件"));
            }

            uploadService.deleteFile(fileMd5);
            return ResponseEntity.ok(Map.of("code", 200, "message", "文件删除成功"));
        } catch (Exception e) {
            return ResponseEntity.status(500)
                    .body(Map.of("code", 500, "message", "文件删除失败: " + e.getMessage()));
        }
    }
}