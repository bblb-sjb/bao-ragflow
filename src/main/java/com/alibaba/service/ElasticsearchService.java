package com.alibaba.service;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch.core.BulkRequest;
import co.elastic.clients.elasticsearch.core.BulkResponse;
import co.elastic.clients.elasticsearch.core.DeleteByQueryRequest;
import co.elastic.clients.elasticsearch.core.bulk.BulkOperation;
import co.elastic.clients.elasticsearch.core.bulk.BulkResponseItem;
import co.elastic.clients.json.JsonData;
import com.alibaba.entity.EsDocument;
import com.alibaba.entity.SearchResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Elasticsearch 服务
 * 负责向量的存储和检索
 */
@Service
public class ElasticsearchService {
    private static final Logger logger = LoggerFactory.getLogger(ElasticsearchService.class);
    private static final String INDEX_NAME = "knowledge_base";

    @Autowired
    private ElasticsearchClient esClient;

    /**
     * 批量索引文档到 Elasticsearch
     *
     * @param documents 文档列表
     */
    public void bulkIndex(List<EsDocument> documents) {
        try {
            logger.info("开始批量索引文档，数量: {}", documents.size());

            // 将文档列表转换为批量操作
            List<BulkOperation> bulkOperations = documents.stream()
                    .map(doc -> BulkOperation.of(op -> op.index(idx -> idx
                            .index(INDEX_NAME)
                            .id(doc.getId())
                            .document(doc)
                    )))
                    .toList();

            // 创建批量请求
            BulkRequest request = BulkRequest.of(b -> b.operations(bulkOperations));

            // 执行批量索引
            BulkResponse response = esClient.bulk(request);

            // 检查错误
            if (response.errors()) {
                logger.error("批量索引过程中发生错误:");
                for (BulkResponseItem item : response.items()) {
                    if (item.error() != null) {
                        logger.error("文档索引失败 - ID: {}, 错误: {}",
                                item.id(), item.error().reason());
                    }
                }
                throw new RuntimeException("批量索引部分失败");
            } else {
                logger.info("批量索引成功，数量: {}", documents.size());
            }
        } catch (Exception e) {
            logger.error("批量索引失败", e);
            throw new RuntimeException("批量索引失败: " + e.getMessage(), e);
        }
    }

    /**
     * 根据 fileMd5 删除文档
     *
     * @param fileMd5 文件 MD5
     */
    public void deleteByFileMd5(String fileMd5) {
        try {
            logger.info("删除文件的所有文档，fileMd5: {}", fileMd5);

            DeleteByQueryRequest request = DeleteByQueryRequest.of(d -> d
                    .index(INDEX_NAME)
                    .query(q -> q.term(t -> t
                            .field("fileMd5")
                            .value(fileMd5)
                    ))
            );

            esClient.deleteByQuery(request);
            logger.info("删除完成，fileMd5: {}", fileMd5);
        } catch (Exception e) {
            logger.error("删除文档失败，fileMd5: {}", fileMd5, e);
            throw new RuntimeException("删除文档失败: " + e.getMessage(), e);
        }
    }

    /**
     * 向量相似度搜索
     *
     * @param queryVector 查询向量
     * @param topK 返回前 K 个结果
     * @return 搜索结果列表
     */
    public List<SearchResult> vectorSearch(float[] queryVector, int topK) {
        try {
            logger.info("开始向量搜索，topK: {}", topK);

            var response = esClient.search(s -> s
                            .index(INDEX_NAME)
                            .size(topK)
                            .query(q -> q
                                    .scriptScore(ss -> ss
                                            .query(q2 -> q2.matchAll(m -> m))
                                            .script(sc -> sc
                                                    .inline(i -> i
                                                            .source("cosineSimilarity(params.query_vector, 'vector') + 1.0")
                                                            .params("query_vector", JsonData.of(queryVector))
                                                    )
                                            )
                                    )
                            ),
                    EsDocument.class
            );

            return response.hits().hits().stream()
                    .map(hit -> {
                        EsDocument doc = hit.source();
                        return new SearchResult(
                                hit.id(),
                                doc.getFileMd5(),
                                doc.getChunkId(),
                                doc.getContent(),
                                hit.score()
                        );
                    })
                    .toList();
        } catch (Exception e) {
            logger.error("向量搜索失败", e);
            throw new RuntimeException("向量搜索失败: " + e.getMessage(), e);
        }
    }

    /**
     * 关键词搜索
     *
     * @param query 查询文本
     * @param topK 返回前 K 个结果
     * @return 搜索结果列表
     */
    public List<SearchResult> keywordSearch(String query, int topK) {
        try {
            logger.info("开始关键词搜索，查询: {}, topK: {}", query, topK);

            var response = esClient.search(s -> s
                            .index(INDEX_NAME)
                            .size(topK)
                            .query(q -> q
                                    .match(m -> m
                                            .field("content")
                                            .query(query)
                                    )
                            ),
                    EsDocument.class
            );

            return response.hits().hits().stream()
                    .map(hit -> {
                        EsDocument doc = hit.source();
                        return new SearchResult(
                                hit.id(),
                                doc.getFileMd5(),
                                doc.getChunkId(),
                                doc.getContent(),
                                hit.score()
                        );
                    })
                    .toList();
        } catch (Exception e) {
            logger.error("关键词搜索失败", e);
            throw new RuntimeException("关键词搜索失败: " + e.getMessage(), e);
        }
    }
}