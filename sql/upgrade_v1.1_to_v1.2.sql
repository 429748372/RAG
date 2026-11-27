-- ============================================
-- 数据库升级脚本 V1.1 → V1.2
-- 功能：新增父子分块 + 评估体系相关字段
-- 注意：这是增量升级脚本，不会删除任何数据！
-- ============================================

-- 使用 rag 数据库
USE rag;

-- ============================================
-- 1. 知识库表：新增父子分块配置字段
-- ============================================
ALTER TABLE rag_knowledge_base
    ADD COLUMN enable_parent_child TINYINT DEFAULT 0 COMMENT '是否启用父子分块 0-否 1-是' AFTER chunk_overlap,
    ADD COLUMN parent_chunk_size INT DEFAULT 1500 COMMENT '父块大小（用于回答，上下文完整）' AFTER enable_parent_child,
    ADD COLUMN child_chunk_size INT DEFAULT 300 COMMENT '子块大小（用于检索，精准度高）' AFTER parent_chunk_size;

-- ============================================
-- 2. 文档片段表：新增父子分块相关字段
-- ============================================
ALTER TABLE rag_document_chunk
    ADD COLUMN chunk_type TINYINT DEFAULT 0 COMMENT '块类型 0-子块(child) 1-父块(parent)' AFTER metadata,
    ADD COLUMN parent_chunk_id BIGINT DEFAULT NULL COMMENT '父块ID（子块关联的父块）' AFTER chunk_type,
    ADD INDEX idx_parent_chunk_id (parent_chunk_id);

-- ============================================
-- 3. 新增：RAG 测试题库表
-- ============================================
DROP TABLE IF EXISTS rag_test_question;
CREATE TABLE rag_test_question (
    id BIGINT NOT NULL COMMENT '主键ID',
    kb_id BIGINT NOT NULL COMMENT '知识库ID',
    question TEXT NOT NULL COMMENT '测试问题',
    standard_answer TEXT COMMENT '标准/参考答案',
    expected_doc_ids VARCHAR(500) DEFAULT NULL COMMENT '期望命中的文档ID列表（逗号分隔）',
    question_type VARCHAR(32) DEFAULT 'fact' COMMENT '问题类型 fact-事实性 summary-总结性 reasoning-推理类',
    difficulty VARCHAR(32) DEFAULT 'medium' COMMENT '难度 easy-简单 medium-中等 hard-困难',
    remark VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_by BIGINT DEFAULT NULL COMMENT '创建人',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '删除标记 0-未删 1-删除',
    PRIMARY KEY (id),
    KEY idx_kb_id (kb_id),
    KEY idx_question_type (question_type),
    KEY idx_difficulty (difficulty)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='RAG 测试题库';

-- ============================================
-- 4. 新增：RAG 评估结果表
-- ============================================
DROP TABLE IF EXISTS rag_evaluation_result;
CREATE TABLE rag_evaluation_result (
    id BIGINT NOT NULL COMMENT '主键ID',
    kb_id BIGINT NOT NULL COMMENT '知识库ID',
    eval_name VARCHAR(200) DEFAULT NULL COMMENT '评估名称',
    -- 检索质量指标
    recall_rate DECIMAL(5,4) DEFAULT 0 COMMENT '召回率',
    precision_rate DECIMAL(5,4) DEFAULT 0 COMMENT '精准率',
    mrr DECIMAL(5,4) DEFAULT 0 COMMENT '平均倒数排名',
    hit_rate DECIMAL(5,4) DEFAULT 0 COMMENT '命中率',
    -- 回答质量指标
    fact_accuracy DECIMAL(5,4) DEFAULT 0 COMMENT '事实准确性',
    completeness DECIMAL(5,4) DEFAULT 0 COMMENT '完整性',
    relevance DECIMAL(5,4) DEFAULT 0 COMMENT '相关性',
    hallucination_rate DECIMAL(5,4) DEFAULT 0 COMMENT '幻觉率',
    -- 用户体验指标
    avg_latency_ms BIGINT DEFAULT 0 COMMENT '平均响应时间（毫秒）',
    avg_tokens INT DEFAULT 0 COMMENT '平均token消耗',
    -- 综合
    overall_score DECIMAL(5,2) DEFAULT 0 COMMENT '综合得分（百分制）',
    total_questions INT DEFAULT 0 COMMENT '测试题总数',
    detail_json LONGTEXT COMMENT '评估详情（JSON）',
    created_by BIGINT DEFAULT NULL COMMENT '创建人',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    deleted TINYINT DEFAULT 0 COMMENT '删除标记 0-未删 1-删除',
    PRIMARY KEY (id),
    KEY idx_kb_id (kb_id),
    KEY idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='RAG 评估结果表';

-- ============================================
-- 5. 新增：文档全文索引（用于混合检索）
-- ============================================
-- 给 rag_document_chunk 的 content 字段加全文索引，用于 BM25 关键词检索
ALTER TABLE rag_document_chunk ADD FULLTEXT INDEX ft_content (content) WITH PARSER ngram;

-- ============================================
-- 升级完成提示
-- ============================================
SELECT '数据库升级完成！V1.1 → V1.2' AS status;
