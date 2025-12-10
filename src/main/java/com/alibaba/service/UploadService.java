package com.alibaba.service;

import com.alibaba.config.KafkaConfig;
import com.alibaba.model.FileProcessingTask;
import com.alibaba.model.FileUpload;
import com.alibaba.repository.FileUploadRepository;
import io.minio.*;
import org.apache.commons.codec.digest.DigestUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.Optional;

/**
 * 文件上传服务
 */
@Service
public class UploadService {
    private static final Logger logger = LoggerFactory.getLogger(UploadService.class);

    @Autowired
    private MinioClient minioClient;

    @Autowired
    private FileUploadRepository fileUploadRepository;

    @Autowired
    private String minioBucketName;

    @Autowired
    private KafkaTemplate<String, Object> kafkaTemplate;

    @Autowired
    private KafkaConfig kafkaConfig;

    /**
     * 上传文件后发送处理任务到 Kafka
     */
    public void sendProcessingTask(String fileMd5, String filePath, String fileName,
                                   String userId, String orgTag, boolean isPublic) {
        try {
            FileProcessingTask task = new FileProcessingTask(
                    fileMd5,
                    filePath,
                    fileName,
                    userId,
                    orgTag,
                    isPublic
            );

            // 发送到 Kafka
            kafkaTemplate.send(kafkaConfig.getFileProcessingTopic(), fileMd5, task);
            logger.info("文件处理任务已发送到 Kafka，fileMd5: {}", fileMd5);
        } catch (Exception e) {
            logger.error("发送文件处理任务失败，fileMd5: {}", fileMd5, e);
            throw new RuntimeException("发送处理任务失败", e);
        }
    }

    /**
     * 上传文件
     *
     * @param file     文件对象
     * @param userId   用户ID
     * @param orgTag   组织标签
     * @param isPublic 是否公开
     * @return 文件 MD5 值
     */
    public String uploadFile(MultipartFile file, String userId, String orgTag, boolean isPublic) {
        try {
            // 1. 计算文件 MD5
            byte[] fileBytes = file.getBytes();
            String fileMd5 = DigestUtils.md5Hex(fileBytes);
            logger.info("文件 MD5: {}, 文件名: {}", fileMd5, file.getOriginalFilename());

            // 2. 检查文件是否已上传（秒传功能）
            Optional<FileUpload> existingFile = fileUploadRepository.findByFileMd5AndUserId(fileMd5, userId);
            if (existingFile.isPresent()) {
                logger.info("文件已存在，跳过上传: {}", fileMd5);
                return fileMd5;
            }

            // 3. 构建存储路径
            String storagePath = buildStoragePath(fileMd5, file.getOriginalFilename());

            // 4. 上传到 MinIO
            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(minioBucketName)
                            .object(storagePath)
                            .stream(file.getInputStream(), file.getSize(), -1)
                            .contentType(file.getContentType())
                            .build()
            );
            logger.info("文件上传成功到 MinIO: {}", storagePath);

            // 5. 保存文件元数据到数据库
            FileUpload fileUpload = new FileUpload();
            fileUpload.setFileMd5(fileMd5);
            fileUpload.setFileName(file.getOriginalFilename());
            fileUpload.setTotalSize(file.getSize());
            fileUpload.setStatus(1); // 已完成
            fileUpload.setUserId(userId);
            fileUpload.setOrgTag(orgTag);
            fileUpload.setPublic(isPublic);
            fileUpload.setStoragePath(storagePath);

            fileUploadRepository.save(fileUpload);
            logger.info("文件元数据保存成功: {}", fileMd5);

            return fileMd5;
        } catch (Exception e) {
            logger.error("文件上传失败", e);
            throw new RuntimeException("文件上传失败: " + e.getMessage(), e);
        }
    }

    /**
     * 构建存储路径
     * 格式：{userId}/{fileMd5}/{fileName}
     */
    private String buildStoragePath(String fileMd5, String fileName) {
        return String.format("%s/%s/%s", fileMd5.substring(0, 2), fileMd5, fileName);
    }

    /**
     * 下载文件
     *
     * @param fileMd5 文件 MD5
     * @return 文件输入流
     */
    public InputStream downloadFile(String fileMd5) {
        try {
            FileUpload fileUpload = fileUploadRepository.findByFileMd5(fileMd5)
                    .orElseThrow(() -> new RuntimeException("文件不存在"));

            return minioClient.getObject(
                    GetObjectArgs.builder()
                            .bucket(minioBucketName)
                            .object(fileUpload.getStoragePath())
                            .build()
            );
        } catch (Exception e) {
            logger.error("文件下载失败: {}", fileMd5, e);
            throw new RuntimeException("文件下载失败: " + e.getMessage(), e);
        }
    }

    /**
     * 获取文件信息
     *
     * @param fileMd5 文件 MD5
     * @return 文件信息
     */
    public FileUpload getFileInfo(String fileMd5) {
        return fileUploadRepository.findByFileMd5(fileMd5)
                .orElseThrow(() -> new RuntimeException("文件不存在"));
    }

    /**
     * 删除文件
     *
     * @param fileMd5 文件 MD5
     */
    public void deleteFile(String fileMd5) {
        try {
            FileUpload fileUpload = fileUploadRepository.findByFileMd5(fileMd5)
                    .orElseThrow(() -> new RuntimeException("文件不存在"));

            // 从 MinIO 删除
            minioClient.removeObject(
                    RemoveObjectArgs.builder()
                            .bucket(minioBucketName)
                            .object(fileUpload.getStoragePath())
                            .build()
            );

            // 从数据库删除
            fileUploadRepository.delete(fileUpload);
            logger.info("文件删除成功: {}", fileMd5);
        } catch (Exception e) {
            logger.error("文件删除失败: {}", fileMd5, e);
            throw new RuntimeException("文件删除失败: " + e.getMessage(), e);
        }
    }
}