# SimpleKnowledge FAQ RAG 服务

基于 [AgentScope Java](https://java.agentscope.io/zh/task/rag.html) 的 **`SimpleKnowledge` + `InMemoryStore`** 实现的工业级初步 FAQ（常见问答）服务。  
通过 Spring Boot 封装入库、向量检索、RAG 对话与索引运维 API，适用于 PoC、内网 FAQ 助手与 RAG 链路验证。

| 项 | 说明 |
|----|------|
| 默认端口 | `8081` |
| AgentScope | `1.1.0-RC2` |
| Java | 17 |
| 向量库 | 内存 `InMemoryStore`（进程内，重启丢失） |
| 模型 | DashScope Embedding + Chat（通义） |

---

## 目录

- [架构概览](#架构概览)
- [项目结构](#项目结构)
- [快速开始](#快速开始)
- [配置说明](#配置说明)
- [FAQ 数据格式](#faq-数据格式)
- [API 文档](#api-文档)
- [RAG 模式](#rag-模式)
- [启动与健康检查](#启动与健康检查)
- [故障排查](#故障排查)
- [生产演进](#生产演进)
- [参考](#参考)

---

## 架构概览

```
┌─────────────────────────────────────────────────────────────────┐
│  Spring Boot (simple-faq-rag :8081)                              │
├─────────────────────────────────────────────────────────────────┤
│  FaqBootstrapRunner          FaqKnowledgeLoader                    │
│       │                            │                             │
│       └─ faq-items.json ──► TextReader ──► addDocuments()        │
│                                        │                         │
│  SimpleKnowledge ◄── EmbeddingModel (DashScope text-embedding)   │
│       │                                                          │
│       └── InMemoryStore (1024 维向量，内存 ANN)                   │
├─────────────────────────────────────────────────────────────────┤
│  POST /retrieve  ──► knowledge.retrieve()                        │
│  POST /chat      ──► ReActAgent + RAGMode (GENERIC / AGENTIC)    │
│  GET  /status    POST /reload                                    │
└─────────────────────────────────────────────────────────────────┘
```

**数据流（入库）**

1. 读取 `classpath:faq/faq-items.json`
2. 每条 FAQ 格式化为「分类 + 问 + 答」文本
3. `TextReader` 分块（默认整段 FAQ 常为 1 个 chunk）
4. `embeddingModel.embed` → `InMemoryStore.add`

**数据流（检索 / 对话）**

- **检索 API**：query 向量化 → 内存库 ANN → `scoreThreshold` 过滤
- **对话 API**：`ReActAgent` 按 `rag-mode` 自动注入知识（GENERIC）或由 Agent 调用工具（AGENTIC）

---

## 项目结构

```
02-simple-kg-code/
├── pom.xml
├── README.md
└── src/main/
    ├── java/io/agentscope/rag/simplefaq/
    │   ├── SimpleFaqApplication.java          # 启动入口
    │   ├── config/
    │   │   ├── SimpleRagProperties.java       # agentscope.rag.simple.*
    │   │   ├── AgentProperties.java           # agentscope.agent.*
    │   │   ├── SimpleKnowledgeConfiguration.java  # ES / Store / Reader Beans
    │   │   ├── ReActAgentConfiguration.java    # ReActAgent（勿用 @ConditionalOnBean）
    │   │   ├── JacksonConfiguration.java      # Instant 序列化（JavaTimeModule）
    │   │   ├── AgentStartupLogger.java        # 启动时打印 Agent 是否就绪
    │   │   └── WebConfiguration.java
    │   ├── faq/
    │   │   ├── FaqItem.java                   # FAQ JSON 模型
    │   │   ├── FaqKnowledgeLoader.java        # 加载 + clear InMemory + addDocuments
    │   │   ├── FaqIndexRegistry.java            # 索引状态（条数、chunk、错误）
    │   │   └── FaqBootstrapRunner.java          # 启动时自动 load
    │   ├── service/                             # 业务层
    │   ├── web/                                 # REST + DTO + 全局异常
    │   └── health/                              # Actuator 健康检查
    └── resources/
        ├── application.yml
        └── faq/faq-items.json                   # 示例 FAQ（可替换）
```

---

## 快速开始

### 前置条件

- JDK 17+
- Maven 3.8+
- 可用的 [DashScope API Key](https://help.aliyun.com/zh/model-studio/)（Embedding + Chat）

### 1. 配置密钥（推荐环境变量）

```bash
export DASHSCOPE_API_KEY=sk-your-real-key
# 可选
export DASHSCOPE_MODEL_NAME=qwen-plus
export DASHSCOPE_EMBEDDING_MODEL=text-embedding-v3
export AGENT_RAG_MODE=GENERIC
```

勿将真实 Key 提交到 Git；`application.yml` 中仅为占位符。

### 2. 启动

```bash
cd 02-simple-kg-code
mvn spring-boot:run
```

或打包后运行：

```bash
mvn -q package -DskipTests
java -jar target/simple-faq-rag-1.0.0-SNAPSHOT.jar
```

### 3. 确认就绪

| 检查项 | 命令 / 地址 |
|--------|-------------|
| Swagger | http://localhost:8081/swagger-ui.html |
| 健康检查 | http://localhost:8081/actuator/health |
| 索引状态 | `curl http://localhost:8081/api/v1/faq/status` |

启动日志中应出现：

```text
FAQ knowledge loaded: items=7, chunks=7, location=classpath:faq/faq-items.json
ReActAgent created: ragMode=GENERIC, model=qwen-plus
ReActAgent bean ready for FAQ chat (ragMode=GENERIC)
```

若使用占位 Key 启动，会跳过自动入库，需手动：

```bash
curl -X POST http://localhost:8081/api/v1/faq/reload
```

---

## 配置说明

配置前缀：`agentscope.rag.simple`（知识库）、`agentscope.agent`（对话 Agent）。

### 知识库 `agentscope.rag.simple`

| 配置项 | 默认值 | 说明 |
|--------|--------|------|
| `enabled` | `true` | 关闭后不创建 SimpleKnowledge 相关 Bean |
| `embedding.api-key` | 环境变量 | DashScope Embedding |
| `embedding.model-name` | `text-embedding-v3` | 与 `dimensions` 匹配 |
| `embedding.dimensions` | `1024` | 须与 InMemoryStore、模型一致 |
| `reader.chunk-size` | `1024` | TextReader 分块大小 |
| `reader.split-strategy` | `PARAGRAPH` | `CHARACTER` / `PARAGRAPH` / `SENTENCE` / `TOKEN` |
| `reader.chunk-overlap` | `0` | 块重叠字符数 |
| `retrieve.limit` | `5` | 默认检索条数 |
| `retrieve.score-threshold` | `0.35` | 相似度阈值 0～1 |
| `faq.bootstrap-on-startup` | `true` | 启动时自动入库 |
| `faq.data-location` | `classpath:faq/faq-items.json` | 支持 `classpath:` / `file:` |
| `faq.reload-enabled` | `true` | 是否允许 `POST /reload` |

### 对话 Agent `agentscope.agent`

| 配置项 | 默认值 | 说明 |
|--------|--------|------|
| `enabled` | `true` | 关闭后无 `ReActAgent`，`/chat` 会报错 |
| `dashscope-api-key` | 同 `DASHSCOPE_API_KEY` | Chat 模型密钥 |
| `model-name` | `qwen-plus` | 对话模型 |
| `rag-mode` | `GENERIC` | `GENERIC` / `AGENTIC` / `NONE` |
| `retrieve.limit` | `3` | Agent 侧 RAG 检索条数 |
| `retrieve.score-threshold` | `0.35` | Agent 侧阈值 |
| `system-prompt` | 见 yml | 约束「仅依据知识库回答」 |

完整示例见 `src/main/resources/application.yml`。

---

## FAQ 数据格式

`src/main/resources/faq/faq-items.json` 为 JSON 数组：

```json
{
  "id": "faq-001",
  "category": "账号",
  "question": "如何重置登录密码？",
  "answer": "在登录页点击「忘记密码」..."
}
```

入库时转换为：

```text
[FAQ-faq-001]
分类: 账号
问: 如何重置登录密码？
答: ...
```

**扩展方式**

1. 编辑 `faq-items.json`（或指向外部 `file:/path/to/faq.json`）
2. `POST /api/v1/faq/reload`（会先 `InMemoryStore.clear()` 再重建）

---

## API 文档

Base URL：`http://localhost:8081`  
在线文档：Swagger UI。

### 索引管理

#### `GET /api/v1/faq/status`

返回索引是否就绪、FAQ 条数、chunk 数、最后加载时间等。

```bash
curl -s http://localhost:8081/api/v1/faq/status | jq .
```

#### `POST /api/v1/faq/reload`

重新加载 FAQ（需 `faq.reload-enabled=true` 且有效 API Key）。

```bash
curl -s -X POST http://localhost:8081/api/v1/faq/reload | jq .
```

---

### 向量检索

#### `POST /api/v1/faq/retrieve`

**请求体**

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| `query` | string | 是 | 用户问题，最长 2000 字符 |
| `limit` | int | 否 | 覆盖默认 Top-K |
| `scoreThreshold` | double | 否 | 覆盖默认阈值 |

```bash
curl -s http://localhost:8081/api/v1/faq/retrieve \
  -H 'Content-Type: application/json' \
  -d '{
    "query": "订单多久可以退款",
    "limit": 3,
    "scoreThreshold": 0.35
  }'
```

**响应示例**

```json
{
  "query": "订单多久可以退款",
  "count": 1,
  "documents": [
    {
      "id": "...",
      "score": 0.82,
      "content": "[FAQ-faq-003]\n分类: 订单\n问: ...",
      "docId": null,
      "chunkId": null
    }
  ]
}
```

索引未就绪时返回 `400`，提示先 `reload`。

---

### RAG 对话

#### `POST /api/v1/faq/chat`

**必须使用 POST + JSON**，浏览器直接打开 URL（GET）会返回 405 说明。

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| `message` | string | 是 | 用户问题 |
| `sessionId` | string | 否 | 回显用，当前未做多轮会话持久化 |

```bash
curl -s http://localhost:8081/api/v1/faq/chat \
  -H 'Content-Type: application/json' \
  -d '{"message": "订单多久可以退款？"}'
```

**响应**

```json
{
  "reply": "根据知识库：未发货订单支持 7 天无理由退款...",
  "sessionId": null
}
```

#### `GET /api/v1/faq/chat`

返回 405 与调用说明（避免误用 GET）。

---

### 错误响应

统一格式 `ApiErrorResponse`：

```json
{
  "timestamp": "2026-05-21T09:40:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "具体原因",
  "path": "/api/v1/faq/chat"
}
```

---

## RAG 模式

通过 `agentscope.agent.rag-mode` 配置（AgentScope `RAGMode`）：

| 模式 | 行为 | FAQ 场景建议 |
|------|------|----------------|
| **GENERIC**（默认） | 每轮用户消息前自动检索并注入 `<retrieved_knowledge>` | 固定 FAQ 问答、实现简单 |
| **AGENTIC** | Agent 自行调用 `retrieve_knowledge` 工具 | 复杂多步、需控制检索时机 |
| **NONE** | 不启用 RAG | 仅调试 Chat |

切换示例：

```bash
export AGENT_RAG_MODE=AGENTIC
mvn spring-boot:run
```

---

## 启动与健康检查

### Actuator

| 端点 | 说明 |
|------|------|
| `/actuator/health` | 含 `faqKnowledge`：chunk 数、是否 ready |
| `/actuator/info` | 应用信息 |
| `/actuator/metrics` | 指标 |

`faqKnowledge` 为 `OUT_OF_SERVICE` 常见原因：占位 API Key 未 reload、入库失败。

### 启动顺序（简要）

1. 创建 `EmbeddingModel`、`InMemoryStore`、`SimpleKnowledge`
2. `FaqBootstrapRunner` 在有效 Key 下执行 `load()`
3. `@DependsOn("faqKnowledge")` 创建 `ReActAgent`
4. `AgentStartupLogger` 打印 Agent 是否就绪

> **实现注意**：`ReActAgentConfiguration` **不要**在类上使用 `@ConditionalOnBean(Knowledge.class)`，否则配置类可能在 `faqKnowledge` 注册前被跳过，导致 `/chat` 报「ReActAgent is not available」。

---

## 故障排查

| 现象 | 可能原因 | 处理 |
|------|----------|------|
| `ReActAgent is not available` | Agent Bean 未创建或占位 Key | 设置 `DASHSCOPE_API_KEY`，看启动日志是否有 `ReActAgent created` |
| `No static resource api/v1/faq/chat` | 使用 GET 访问 | 改为 `POST` + `Content-Type: application/json` |
| `FAQ knowledge base is not ready` | 未入库 | `POST /api/v1/faq/reload` 或检查 Embedding Key |
| `Instant` 序列化错误 | Jackson 未注册 JSR310 | 已由 `JacksonConfiguration` 修复，需重新编译 |
| 检索结果为空 | 阈值过高或问法差异大 | 降低 `score-threshold` 或改写 query |
| 启动跳过 FAQ bootstrap | Key 含 `your-` / `sk-your` | 配置真实 Key 后 reload |

### 测试

```bash
mvn test
```

---

## 生产演进

当前 **`InMemoryStore` 仅适合单实例 PoC**：

| 限制 | 说明 |
|------|------|
| 重启丢失 | 需重新 `reload` 或开启 `bootstrap-on-startup` |
| 多副本不共享 | 每实例一份索引，无法水平扩展检索 |
| 内存上限 |  FAQ 量大时受 JVM 堆限制 |

**推荐演进路径**（参见仓库根目录 [README-RAG.md](../README-RAG.md)）：

1. 向量库改为 `QdrantStore` / `PgVectorStore` / `ElasticsearchStore`
2. 入库改为异步任务 + 版本管理
3. 增加评测集与 `scoreThreshold` 调参
4. 多轮会话用 `sessionId` + Memory 持久化

---

## 参考

- [AgentScope Java RAG 文档](https://java.agentscope.io/zh/task/rag.html)
- [仓库 RAG 调研总览](../README-RAG.md)
- [GitHub agentscope-java](https://github.com/agentscope-ai/agentscope-java)
- 示例：`ElasticsearchRAGExample`、`RAGExample`（官方 examples）

---

## 仓库

本模块可单独克隆运行：

```bash
git clone git@github.com:qjli/agentscope-rag.git
cd agentscope-rag
```
