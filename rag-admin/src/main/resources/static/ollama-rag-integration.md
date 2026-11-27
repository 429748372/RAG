# Spring Boot RAG + Ollama 本地模型集成

在 Spring Boot RAG 项目中集成 Ollama 本地大模型，实现纯本地运行的文档问答系统。

## 架构概览

```text
┌──────────────────────────────────────────────┐
│              Spring Boot RAG                   │
│  ┌────────────┐  ┌──────────┐  ┌───────────┐  │
│  │ OllamaProvider │  │ Memory   │  │ 文档解析   │  │
│  │              │  │ VectorStore │  │           │  │
│  └──────┬───────┘  └──────────┘  └───────────┘  │
└─────────┼────────────────────────────────────────┘
          │
┌─────────┴────────────────────────────────────────┐
│              Ollama Docker (端口 11434)            │
│  ┌────────────────┐  ┌────────────────────────┐   │
│  │ qwen2:7b (聊天) │  │ nomic-embed-text(向量)  │   │
│  └────────────────┘  └────────────────────────┘   │
└──────────────────────────────────────────────────┘
```

## Ollama Docker 部署

### 创建容器（带数据卷持久化）

```bash
# 创建数据卷存储模型文件
docker volume create ollama-data

# 启动容器（带 embeddings 支持）
docker run -d --name ollama -p 11434:11434 --restart always \
  -v ollama-data:/root/.ollama \
  ollama/ollama
```

**重要：** 一定要用 `-v ollama-data:/root/.ollama` 挂载数据卷，否则容器删除后模型数据会丢失。

### 拉取模型

```bash
# 聊天模型（推荐中文模型）
docker exec ollama ollama pull qwen2:7b        # 4.4GB，中文效果好
docker exec ollama ollama pull qwen2:3b        # 2GB，速度更快

# 专门 embedding 模型（中英文都支持）
docker exec ollama ollama pull nomic-embed-text  # 274MB，768维
```

### 模型选择建议

| 用途 | 推荐模型 | 大小 | 向量维度 |
|------|---------|------|---------|
| 聊天（中文） | qwen2:7b | 4.4GB | — |
| 聊天（中文轻量） | qwen2:3b | 2.0GB | — |
| 聊天（英文） | llama3.1:8b | 4.7GB | — |
| 向量化 | nomic-embed-text | 274MB | 768 |
| 向量化 | bge-m3 | 1.3GB | 1024 |

**建议：** 聊天模型和 embedding 模型分开使用，专门的 embedding 模型效果更好，且节省主模型资源。

## OllamaProvider 实现

### 关键点：API 格式不同

Ollama 的聊天和向量化使用不同的 API 格式：

| 功能 | 路径 | 格式 |
|------|------|------|
| 聊天 | `/v1/chat/completions` | OpenAI 兼容，可直接复用 BaseOpenAiCompatibleProvider |
| 向量化 | `/api/embeddings` | 原生格式，需重写 embed 方法 |

### 请求/响应格式差异

**Chat（OpenAI 兼容）：**
```json
// 请求
{"model": "qwen2:7b", "messages": [...], "stream": false}
// 响应
{"choices": [{"message": {"content": "..."}}], "usage": {...}}
```

**Embedding（Ollama 原生）：**
```json
// 请求
{"model": "nomic-embed-text", "prompt": "text"}  // 注意是 prompt 不是 input
// 响应
{"embedding": [0.123, -0.456, ...]}  // 直接返回数组，没有 data 包装
```

### Provider 实现模板

```java
@Slf4j
public class OllamaProvider extends BaseOpenAiCompatibleProvider {

    private static final String DEFAULT_BASE_URL = "http://localhost:11434";

    @Override
    protected String getChatEndpoint() {
        return baseUrl + "/v1/chat/completions";  // OpenAI 兼容
    }

    @Override
    protected String getEmbeddingEndpoint() {
        return baseUrl + "/api/embeddings";       // Ollama 原生
    }

    @Override
    protected String getApiKey() {
        return "ollama";  // 不需要真实 Key，但 header 需要传
    }

    // 必须重写 embed 方法，因为请求/响应格式不同
    @Override
    public EmbeddingResponse embed(EmbeddingRequest request) {
        // 循环调用（Ollama 一次只支持一个 prompt）
        for (String text : request.getTexts()) {
            body.put("model", model);
            body.put("prompt", text);  // 注意不是 input
            // 执行 HTTP 请求...
            embeddingArr = json.getJSONArray("embedding");  // 直接取，没有 data 包装
        }
    }
}
```

### 在 LlmProviderFactory 中注册

```java
case "ollama" -> new OllamaProvider(config);
```

### 处理本地模型无 API Key

```java
boolean isLocal = "ollama".equalsIgnoreCase(name);
if (!isLocal && (config.getApiKey() == null || config.getApiKey().isEmpty())) {
    log.warn("LLM provider [{}] apiKey is empty, skip", name);
    return;
}
```

## 配置示例

```yaml
rag:
  llm:
    default-provider: ollama
    default-chat-model: qwen2:7b
    default-embedding-model: nomic-embed-text
    default-dimension: 768
    providers:
      ollama:
        api-key: ollama
        base-url: http://localhost:11434
        chat-model: qwen2:7b
        embedding-model: nomic-embed-text
        embedding-dimension: 768
        temperature: 0.7
        max-tokens: 2048
```

## 已知 Bug 和修复

### Bug 1: QaServiceImpl 中模型名错误

```java
// ❌ 错误：把 provider 名当成了模型名
.model(kb.getEmbeddingProvider())  // 传入 "ollama" 而不是 "qwen2:7b"

// ✅ 正确：不传 model，让 provider 使用配置中的默认模型
// 不设置 .model(...)
```

### Bug 2: 知识库 embedding 提供商未更新

如果知识库是在配置 APi Key 之前创建的，数据库中存储的 `embedding_provider` 和 `embedding_model` 可能是旧值。需要更新：

```sql
UPDATE rag_knowledge_base 
SET embedding_provider = 'ollama', 
    embedding_model = 'nomic-embed-text',
    embedding_dimension = 768
WHERE id = ?;
```

### Bug 3: 模型首次加载慢

第一次调用 LLM 时，需要把模型加载到内存（约 10-30 秒），之后响应就快了。这不是 bug，是正常行为。

## 向量存储选择

| 类型 | 适用场景 | 持久化 |
|------|---------|--------|
| memory | 开发/测试/小数据量 | 服务重启后丢失 |
| milvus | 生产/大数据量 | 需要部署 Milvus 集群 |

**开发阶段建议用 memory 类型**，简化部署。如果之前创建了 milvus 类型，需修改：

```sql
UPDATE rag_knowledge_base SET vector_store_type = 'memory' WHERE id = ?;
```

改完后还需要**重新解析文档**（因为之前的向量存到了错误的存储中）。

## 验证流程

```bash
# 1. 验证 Ollama 服务
curl http://localhost:11434/api/tags

# 2. 验证 Chat
curl -X POST http://localhost:11434/v1/chat/completions \
  -H "Content-Type: application/json" \
  -d '{"model": "qwen2:7b", "messages": [{"role": "user", "content": "你好"}], "stream": false}'

# 3. 验证 Embedding（原生 API）
curl -X POST http://localhost:11434/api/embeddings \
  -H "Content-Type: application/json" \
  -d '{"model": "nomic-embed-text", "prompt": "hello"}'

# 4. 验证完整的 RAG 问答
curl -X POST http://localhost:8080/api/qa/ask \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"kbId": 1001, "question": "问题", "topK": 5, "scoreThreshold": 0.3}'
```