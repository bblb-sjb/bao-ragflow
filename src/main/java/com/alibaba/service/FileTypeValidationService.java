package com.alibaba.service;

import org.springframework.stereotype.Service;

import java.util.Set;

/**
 * 文件类型验证服务
 */
@Service
public class FileTypeValidationService {
    
    // 支持的文件类型
    private static final Set<String> SUPPORTED_EXTENSIONS = Set.of(
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
            "txt", "md", "csv"
    );

    /**
     * 验证文件类型
     *
     * @param fileName 文件名
     * @return 是否支持
     */
    public boolean isSupportedFileType(String fileName) {
        if (fileName == null || fileName.isEmpty()) {
            return false;
        }
        
        String extension = getFileExtension(fileName).toLowerCase();
        return SUPPORTED_EXTENSIONS.contains(extension);
    }

    /**
     * 获取文件扩展名
     */
    private String getFileExtension(String fileName) {
        int lastDotIndex = fileName.lastIndexOf('.');
        if (lastDotIndex == -1 || lastDotIndex == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(lastDotIndex + 1);
    }
}