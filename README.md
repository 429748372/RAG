# 企业级 RAG 知识库开发框架

基于 Java 21 + Spring Boot 3 的企业级 RAG（检索增强生成）知识库系统。

## 🎯 项目特性

- **多 LLM 提供商支持**：OpenAI / 通义千问 / Kimi / DeepSeek / Claude，基于 OpenAI 兼容协议
- **多向量数据库支持**：Milvus / Elasticsearch / Pinecone / Chroma，可插拔架构
- **多种文档格式支持**：PDF / Word / Excel / PPT / TXT / Markdown / HTML 等
- **智能文档切分**：递归字符切分，支持中文优化
- **企业级特性**：RBAC 权限、多租户、操作审计、限流
- **完整管理后台**：基于 Vue 3 + Element Plus 的 Web 管理界面
- **开放 API**：RESTful API，支持第三方接入
- **流式输出**：支持 SSE 流式问答响应

## 📁 项目结构

```
enterprise-rag-framework/
├── rag-common/          # 通用模块（工具类、异常、常量）
├── rag-domain/          # 领域模块（实体、VO、DTO、枚举）
├── rag-mapper/          # 数据访问层（MyBatis-Plus）
├── rag-llm/             # LLM 接入模块（多提供商适配）
├── rag-vector/          # 向量数据库模块（可插拔）
├── rag-parser/          # 文档解析模块（多格式 + 智能分块）
├── rag-service/         # 业务逻辑层
├── rag-admin/           # Web 管理后台（Spring Boot + 前端）
├── rag-api/             # 对外开放 API 服务
├── sql/                 # 数据库脚本
└── docs/                # 文档
```

## 🚀 快速开始

### 1. 环境要求
- JDK 21+
- Maven 3.8+
- MySQL 8.0+
- Redis 6.0+（可选，用于缓存）
- Milvus 2.x（可选，默认使用内存向量存储）

### 2. 初始化数据库

```bash
mysql -u root -p < sql/init.sql
```

默认管理员账号：`admin / admin123`

### 3. 配置 LLM API Key

编辑 `rag-admin/src/main/resources/application.yml`：

```yaml
rag:
  llm:
    default-provider: deepseek  # 默认提供商
    providers:
      deepseek:
        api-key: "your-deepseek-api-key"
      openai:
        api-key: "your-openai-api-key"
      qwen:
        api-key: "your-qwen-api-key"
      kimi:
        api-key: "your-kimi-api-key"
```

### 4. 启动管理后台

```bash
cd rag-admin
mvn spring-boot:run
```

访问：http://localhost:8080

### 5. 启动开放 API

```bash
cd rag-api
mvn spring-boot:run
```

访问：http://localhost:8081

## 📖 使用流程

1. **登录系统**：使用默认账号 admin/admin123 登录
2. **创建知识库**：在「知识库管理」中新建知识库
3. **上传文档**：在「文档管理」中上传文档，系统自动解析并向量化
4. **智能问答**：在「智能问答」中选择知识库，开始提问

## 🔧 技术架构

### LLM 适配层
```
ChatService / EmbeddingService
         ↓
BaseOpenAiCompatibleProvider  (OpenAI 协议基类)
    ├── OpenAiProvider        # OpenAI
    ├── QwenProvider          # 通义千问
    ├── KimiProvider          # Kimi (Moonshot)
    ├── DeepSeekProvider      # DeepSeek
    └── ClaudeProvider        # Claude
```

### 向量存储适配层
```
VectorStore 接口
    ├── MemoryVectorStore     # 内存存储（开箱即用，开发测试）
    ├── MilvusVectorStore     # Milvus 向量数据库
    └── ... 可扩展其他
```

### RAG 工作流
```
用户提问 → 问题向量化 → 向量检索 → 召回结果重排序
    → Prompt 组装 → LLM 生成 → 返回答案 + 引用来源
```

## 📝 API 文档

### 管理后台 API
| 方法 | 路径 | 说明 |
|------|------|------|
| POST | /api/login | 登录 |
| POST | /api/logout | 退出 |
| GET | /api/knowledge-base/page | 知识库列表 |
| POST | /api/knowledge-base | 创建知识库 |
| DELETE | /api/knowledge-base/{id} | 删除知识库 |
| POST | /api/document/upload | 上传文档 |
| GET | /api/document/page | 文档列表 |
| POST | /api/document/reparse/{id} | 重新解析文档 |
| POST | /api/qa/ask | 问答 |

### 开放 API
| 方法 | 路径 | 说明 |
|------|------|------|
| POST | /v1/qa/ask | 问答 |
| GET | /v1/knowledge-bases | 知识库列表 |
| GET | /v1/knowledge-bases/{id} | 知识库详情 |

## 📊 数据库表

- `sys_user` - 用户表
- `rag_knowledge_base` - 知识库表
- `rag_document` - 文档表
- `rag_document_chunk` - 文档片段表
- `rag_qa_record` - 问答记录表

## 🔮 后续规划

- [ ] 支持更多向量数据库（Elasticsearch、Pinecone、Chroma）
- [ ] 文档 OCR 识别（图片型 PDF）
- [ ] 知识图谱融合
- [ ] 多轮对话上下文管理
- [ ] Prompt 模板管理
- [ ] 评估测试集 & 效果评测
- [ ] 知识库版本管理
- [ ] 团队协作 & 权限细化
- [ ] 插件系统

## 📄 License

MIT License
