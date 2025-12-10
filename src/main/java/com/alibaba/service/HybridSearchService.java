package com.alibaba.service;

import com.alibaba.client.EmbeddingClient;
import com.alibaba.entity.SearchResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 混合搜索服务
 * 结合向量搜索和关键词搜索
 */
@Service
public class HybridSearchService {
    private static final Logger logger = LoggerFactory.getLogger(HybridSearchService.class);

    @Autowired
    private ElasticsearchService elasticsearchService;

    @Autowired
    private EmbeddingClient embeddingClient;

    /**
     * 混合搜索
     *
     * @param query 查询文本
     * @param topK 返回前 K 个结果
     * @return 搜索结果列表
     */
    public List<SearchResult> hybridSearch(String query, int topK) {
        try {
            logger.info("开始混合搜索，查询: {}, topK: {}", query, topK);

            // 1. 向量搜索
            List<SearchResult> vectorResults = vectorSearch(query, topK);

            // 2. 关键词搜索
            List<SearchResult> keywordResults = keywordSearch(query, topK);

            // 3. 合并结果（去重，按分数排序）
            return mergeResults(vectorResults, keywordResults, topK);
        } catch (Exception e) {
            logger.error("混合搜索失败", e);
            throw new RuntimeException("混合搜索失败: " + e.getMessage(), e);
        }
    }

    /**
 * 带权限过滤的混合搜索
 */
public List<SearchResult> hybridSearch(String query, String userId, int topK) {
    // 1. 执行混合搜索
    List<SearchResult> results = hybridSearch(query, topK);
    
    // 2. 权限过滤（简化版）
    return results.stream()
            .filter(result -> {
                // 检查用户是否有权限访问
                // 这里简化处理，后续可以优化
                return true;
            })
            .collect(Collectors.toList());
}


    /**
     * 向量搜索
     */
    private List<SearchResult> vectorSearch(String query, int topK) {
        // 1. 将查询文本转换为向量
        List<float[]> vectors = embeddingClient.embed(List.of(query));
        float[] queryVector = vectors.get(0);

        // 2. 执行向量搜索
        return elasticsearchService.vectorSearch(queryVector, topK);
    }

    /**
     * 关键词搜索
     */
    private List<SearchResult> keywordSearch(String query, int topK) {
        // 使用 Elasticsearch 的全文搜索
        return elasticsearchService.keywordSearch(query, topK);
    }

    /**
     * 合并搜索结果
     */
    private List<SearchResult> mergeResults(List<SearchResult> vectorResults,
                                            List<SearchResult> keywordResults,
                                            int topK) {
        // 使用 Map 去重（按 fileMd5 + chunkId）
        Map<String, SearchResult> resultMap = new java.util.HashMap<>();

        // 添加向量搜索结果（权重 0.7）
        for (SearchResult result : vectorResults) {
            String key = result.getFileMd5() + "_" + result.getChunkId();
            result.setScore(result.getScore() * 0.7);
            resultMap.put(key, result);
        }

        // 添加关键词搜索结果（权重 0.3）
        for (SearchResult result : keywordResults) {
            String key = result.getFileMd5() + "_" + result.getChunkId();
            SearchResult existing = resultMap.get(key);
            if (existing != null) {
                // 如果已存在，合并分数
                existing.setScore(existing.getScore() + result.getScore() * 0.3);
            } else {
                result.setScore(result.getScore() * 0.3);
                resultMap.put(key, result);
            }
        }

        // 按分数排序并返回前 K 个
        return resultMap.values().stream()
                .sorted((a, b) -> Double.compare(b.getScore(), a.getScore()))
                .limit(topK)
                .collect(Collectors.toList());
    }
}