-- ============================================
-- 企业级 RAG 知识库框架 数据库脚本
-- ============================================

CREATE DATABASE IF NOT EXISTS rag_framework DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE rag_framework;

-- 用户表
DROP TABLE IF EXISTS sys_user;
CREATE TABLE sys_user (
    id BIGINT NOT NULL COMMENT '主键ID',
    username VARCHAR(64) NOT NULL COMMENT '用户名',
    password VARCHAR(128) NOT NULL COMMENT '密码（MD5加密）',
    nickname VARCHAR(64) DEFAULT NULL COMMENT '昵称',
    email VARCHAR(128) DEFAULT NULL COMMENT '邮箱',
    phone VARCHAR(32) DEFAULT NULL COMMENT '手机号',
    avatar VARCHAR(255) DEFAULT NULL COMMENT '头像',
    status TINYINT DEFAULT 1 COMMENT '状态 0-禁用 1-启用',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '删除标记 0-未删 1-删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统用户表';

-- 知识库表
DROP TABLE IF EXISTS rag_knowledge_base;
CREATE TABLE rag_knowledge_base (
    id BIGINT NOT NULL COMMENT '主键ID',
    name VARCHAR(128) NOT NULL COMMENT '知识库名称',
    description VARCHAR(500) DEFAULT NULL COMMENT '知识库描述',
    vector_store_type VARCHAR(32) DEFAULT 'milvus' COMMENT '向量存储类型',
    vector_index_name VARCHAR(128) DEFAULT NULL COMMENT '向量索引名',
    embedding_provider VARCHAR(32) DEFAULT NULL COMMENT 'Embedding提供商',
    embedding_model VARCHAR(64) DEFAULT NULL COMMENT 'Embedding模型',
    embedding_dimension INT DEFAULT 1536 COMMENT '向量维度',
    chunk_size INT DEFAULT 500 COMMENT '分块大小',
    chunk_overlap INT DEFAULT 50 COMMENT '分块重叠',
    status TINYINT DEFAULT 1 COMMENT '状态 0-禁用 1-启用',
    created_by BIGINT DEFAULT NULL COMMENT '创建人',
    updated_by BIGINT DEFAULT NULL COMMENT '更新人',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '删除标记 0-未删 1-删除',
    PRIMARY KEY (id),
    KEY idx_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='知识库表';

-- 文档表
DROP TABLE IF EXISTS rag_document;
CREATE TABLE rag_document (
    id BIGINT NOT NULL COMMENT '主键ID',
    kb_id BIGINT NOT NULL COMMENT '知识库ID',
    title VARCHAR(255) NOT NULL COMMENT '文档标题',
    file_name VARCHAR(255) DEFAULT NULL COMMENT '原文件名',
    file_type VARCHAR(32) DEFAULT NULL COMMENT '文件类型',
    file_size BIGINT DEFAULT 0 COMMENT '文件大小（字节）',
    file_path VARCHAR(500) DEFAULT NULL COMMENT '文件存储路径',
    file_url VARCHAR(500) DEFAULT NULL COMMENT '文件访问URL',
    chunk_count INT DEFAULT 0 COMMENT '分块数量',
    status TINYINT DEFAULT 0 COMMENT '状态 0-待处理 1-解析中 2-已解析 3-向量化中 4-完成 5-失败',
    error_msg VARCHAR(1000) DEFAULT NULL COMMENT '错误信息',
    created_by BIGINT DEFAULT NULL COMMENT '上传人',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '删除标记 0-未删 1-删除',
    PRIMARY KEY (id),
    KEY idx_kb_id (kb_id),
    KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='文档表';

-- 文档片段表
DROP TABLE IF EXISTS rag_document_chunk;
CREATE TABLE rag_document_chunk (
    id BIGINT NOT NULL COMMENT '主键ID',
    kb_id BIGINT NOT NULL COMMENT '知识库ID',
    doc_id BIGINT NOT NULL COMMENT '文档ID',
    chunk_index INT DEFAULT 0 COMMENT '块索引',
    content TEXT COMMENT '块内容',
    vector_id VARCHAR(128) DEFAULT NULL COMMENT '向量ID',
    word_count INT DEFAULT 0 COMMENT '字数',
    token_count INT DEFAULT 0 COMMENT 'Token数',
    metadata TEXT COMMENT '元数据（JSON）',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    deleted TINYINT DEFAULT 0 COMMENT '删除标记 0-未删 1-删除',
    PRIMARY KEY (id),
    KEY idx_doc_id (doc_id),
    KEY idx_kb_id (kb_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='文档片段表';

-- 问答记录表
DROP TABLE IF EXISTS rag_qa_record;
CREATE TABLE rag_qa_record (
    id BIGINT NOT NULL COMMENT '主键ID',
    kb_id BIGINT NOT NULL COMMENT '知识库ID',
    user_id BIGINT DEFAULT NULL COMMENT '用户ID',
    question TEXT COMMENT '问题',
    answer TEXT COMMENT '回答',
    model VARCHAR(64) DEFAULT NULL COMMENT '模型',
    prompt_tokens INT DEFAULT 0 COMMENT '提示Token',
    completion_tokens INT DEFAULT 0 COMMENT '补全Token',
    total_tokens INT DEFAULT 0 COMMENT '总Token',
    cost DECIMAL(10,6) DEFAULT 0 COMMENT '费用',
    source_docs TEXT COMMENT '引用文档（JSON）',
    latency_ms BIGINT DEFAULT 0 COMMENT '耗时（毫秒）',
    session_id VARCHAR(128) DEFAULT NULL COMMENT '会话ID',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    deleted TINYINT DEFAULT 0 COMMENT '删除标记 0-未删 1-删除',
    PRIMARY KEY (id),
    KEY idx_kb_id (kb_id),
    KEY idx_user_id (user_id),
    KEY idx_session_id (session_id),
    KEY idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='问答记录表';

-- 初始化数据
-- 默认管理员账号 admin/admin123（MD5: 0192023a7bbd73250516f069df18b500）
INSERT INTO sys_user (id, username, password, nickname, status) VALUES
(1, 'admin', '0192023a7bbd73250516f069df18b500', '系统管理员', 1);

-- 默认知识库
INSERT INTO rag_knowledge_base (id, name, description, vector_store_type, vector_index_name,
    embedding_provider, embedding_model, embedding_dimension, chunk_size, chunk_overlap, status, created_by) VALUES
(1001, '默认知识库', '系统默认创建的知识库，用于测试和快速开始。',
 'memory', 'kb_1001', 'deepseek', 'deepseek-embedding', 1536, 500, 50, 1, 1);
