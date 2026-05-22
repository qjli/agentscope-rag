# SimpleKnowledge + Elasticsearch 演进指南

> **文档来源**：整合对话 `6a2ac5bb-7503-45dc-885b-bf7a1b03331d`（工业级差距 + ES 核心方案）、`67d04f95-1083-4bf0-b84e-d0fe68ab010e`（向量库技术落点说明）。  
> **关联工程**：[`02-simple-kg-code/`](02-simple-kg-code/)（当前 PoC：`SimpleKnowledge` + `InMemoryStore` + FAQ API）  
> **目标读者**：要在 AgentScope Java 上把 RAG 从 PoC 推到「可持久化、可扩展」的团队。

---

## 目录

1. [结论先行](#一结论先行)
2. [当前基线](#二当前基线)
3. [与工业级的差距](#三与工业级的差距)
4. [向量库技术在哪里](#四向量库技术在哪里)
5. [SimpleKnowledge + ES 技术方案](#五simpleknowledge--es-技术方案)
6. [统一演进路线](#六统一演进路线)
7. [附录](#七附录)

---

## 一、结论先行

| 问题 | 答案 |
|------|------|
| `02-simple-kg-code` 现在算什么？ | **AgentScope RAG 的工程化 PoC**（REST、配置、健康检查、reload 合格） |
| 离工业级最远的是什么？ | **InMemory 无持久化 + 无评测闭环 + 检索能力单一** |
| 向量库代码写在哪？ | **不在业务包**，在 AgentScope `VDBStoreBase` 实现（`InMemoryStore` / `ElasticsearchStore`） |
| 最小升级路径？ | **`InMemoryStore` → `ElasticsearchStore`** + 通用入库 API + 按 `doc_id` 维护索引 |
| 改上层业务多吗？ | **少**：换 Store Bean，`Knowledge.retrieve` / `addDocuments` 不变 |

**逻辑链**：工业级差距的第一道门槛是**持久化向量索引** → ES 是 AgentScope 已内置的 `VDBStoreBase` 实现 → 工程侧只需装配 Bean、补 `doc_id` 级运维，不必自研 ANN。

---

## 二、当前基线

### 2.1 架构（PoC）

```
classpath FAQ JSON
    → FaqKnowledgeLoader → TextReader → SimpleKnowledge.addDocuments()
    → InMemoryStore（进程内，1024 维，余弦相似度全量扫描）
    → POST /retrieve、POST /chat（ReActAgent + GENERIC）
```

| 项 | 当前值 |
|----|--------|
| 工程 | `02-simple-kg-code`，端口 `8081` |
| AgentScope | `1.1.0-RC2` |
| 向量库 | `InMemoryStore` |
| Embedding | DashScope `text-embedding-v3`，1024 维 |
| 数据 | `classpath:faq/faq-items.json`，reload 时 `clear()` 全量重建 |

### 2.2 已具备（可保留）

- Spring Boot 分层：Config / Service / REST / Health / 全局异常  
- `SimpleKnowledge` + `RetrieveConfig`（limit、scoreThreshold）  
- `ReActAgent` + `RAGMode.GENERIC`（可切 AGENTIC）  
- FAQ 热加载与索引状态注册（`FaqIndexRegistry`）

### 2.3 核心配置类（向量库选型入口）

`SimpleKnowledgeConfiguration` 中创建 `VDBStoreBase` 并注入 `SimpleKnowledge`——**这是本仓库对向量库的唯一显式决策点**。

---

## 三、与工业级的差距

> 对照对象：`02-simple-kg-code` 现状 vs 可 7×24 运行的 RAG/知识库服务。  
> 量级参考：从 PoC 到小规模生产，通常还需 **约 3～6 个月工程**（视合规与规模而定）。

### 3.1 总览

| 维度 | 当前水平 | 工业级目标 |
|------|----------|------------|
| 整体 | 可演示 / 内网试点 | 可扩展、可审计、可评测 |
| 数据层 | 内存向量 + FAQ JSON | 持久化向量库 + ETL + 增量更新 |
| 检索 | 单向量 + 固定阈值 | Hybrid / Rerank / 评测调参 |
| 运维 | Actuator + 日志 | Metrics、告警、备份、多实例 |

**工程壳子已合格**；差距集中在 **数据与检索底座、质量闭环、生产运维**。

### 3.2 分维度差距（与 ES 演进的关联）

| 层次 | 当前 | 工业级 | **ES 方案覆盖度** |
|------|------|--------|-------------------|
| **1. 向量与索引** | `InMemoryStore`，重启丢失 | Qdrant / PGvector / **ES 集群** | ✅ 本方案主解决 |
| | 无备份、无多副本 | 快照、RPO/RTO | ⚠️ 依赖 ES 运维，应用未做 |
| | 无租户隔离 | 分 collection + ACL | ❌ 二期 `payload.tenant_id` |
| | 仅全量 reload | 按 `doc_id` upsert/删除 | ✅ 应用层 `delete_by_query` |
| **2. 入库** | classpath JSON 同步阻塞 | 异步 ETL、审核、多格式 | ❌ 仅文本 + 可选 FAQ adapter |
| **3. 检索质量** | 单向量 + 0.35 阈值 | Hybrid + Rerank + 评测 | ❌ ES Store 仅 kNN |
| **4. Agent** | GENERIC、无会话持久化 | 多轮、流式、溯源、转人工 | ❌ 接口可复用，能力未做 |
| **5. 安全** | 无鉴权，reload 开放 | RBAC、审计、KMS | ❌ |
| **6. 可观测** | health 仅「有 chunk」 | 延迟、空结果率、链路追踪 | ⚠️ 最小 status + 日志 |
| **7. 测试发布** | 少量单测 | 黄金集 CI、压测 | ❌ |
| **8. 成本** | 每问 embed+chat | 缓存、分池、归因 | ❌ |

**结论**：换 **ElasticsearchStore** 解决的是差距表第 1 行（持久化 + 多实例共享索引），**不能**单靠换库达到「全面工业级」。

### 3.3 架构对照

```mermaid
flowchart TB
    subgraph now["当前 PoC"]
        JSON[faq-items.json]
        SK1[SimpleKnowledge]
        MEM[InMemoryStore]
        API1[Spring REST]
        JSON --> SK1 --> MEM
        API1 --> SK1
    end

    subgraph target["ES 核心目标（本 README 主路径）"]
        SRC[文本/API/可选 FAQ]
        ING[IngestService]
        SK2[SimpleKnowledge]
        ES[(Elasticsearch\ndense_vector + kNN)]
        API2["/api/v1/kb/*"]
        SRC --> ING --> SK2 --> ES
        API2 --> ING & SK2
    end

    subgraph industrial["完整工业级（后续）"]
        ETL[异步 ETL]
        HYB[Hybrid + Rerank]
        OBS[评测 / 监控 / 鉴权]
        ETL --> ES
        HYB --> ES
        OBS --> API2
    end
```

### 3.4 按场景的「最小补齐」

| 场景 | 在 ES 方案之上还要什么 |
|------|------------------------|
| 内网 FAQ &lt;500 条 | 鉴权 + 50～200 条黄金集评测 |
| 企业多轮客服 | 会话存储 + Hybrid/Rerank + 转人工 |
| 多租户 SaaS | 租户过滤 + 限流 + 审计 |
| 强合规 | 私有化 Embed/LLM + 全内网 |

### 3.5 差距驱动的优先级（与第六章合并）

```
P0  ← 工业级门槛：持久化向量库（ES）+ doc_id 维护 + 鉴权（最小）
P1  ← 效果与稳定：评测集、Metrics、增量入库、引用溯源
P2  ← 规模化：Hybrid、异步 ETL、多租户、K8s 蓝绿索引
```

---

## 四、向量库技术在哪里

> 避免「在 FAQ 业务代码里找向量检索实现」——那里只有编排调用。

### 4.1 三层职责

```
Spring Boot（02-simple-kg-code）
  └─ 创建 VDBStoreBase Bean、调用 Knowledge API
        ↓
SimpleKnowledge（AgentScope）
  └─ embed → embeddingStore.add / search（编排，非向量引擎）
        ↓
VDBStoreBase 实现（agentscope-extensions-rag-simple）  ← 向量库技术实体
  ├─ InMemoryStore      ← 当前
  └─ ElasticsearchStore ← 目标
```

- **Controller / Service**：只调 `faqKnowledge.retrieve()` / `addDocuments()`，**不**直接 `store.search()`。  
- **FaqKnowledgeLoader**：JSON → TextReader → `addDocuments()`；`clear()` 仅针对 `InMemoryStore`。

### 4.2 本仓库中的落点

| 位置 | 作用 |
|------|------|
| `SimpleKnowledgeConfiguration` | `InMemoryStore.builder().dimensions(1024)` + 注入 `SimpleKnowledge` |
| `FaqKnowledgeLoader.clearVectorStore()` | reload 前 `InMemoryStore.clear()` |
| `FaqRetrieveService` | `faqKnowledge.retrieve(...)` |
| `pom.xml` | `agentscope-extensions-rag-simple`（含 Store 实现） |

### 4.3 AgentScope 中的向量库契约

**接口 `VDBStoreBase`**（`io.agentscope.core.rag.store`）：

| 方法 | 语义 |
|------|------|
| `add(List<Document>)` | 批量写入（须已带 embedding） |
| `search(SearchDocumentDto)` | 相似度检索，结果带 score |
| `delete(String id)` | 按 chunk 级 `_id` 删除 |

**`SimpleKnowledge` 编排**（入库 / 检索必经 Store）：

- 入库：`embeddingModel.embed` → `embeddingStore.add`  
- 检索：`embeddingModel.embed(query)` → `embeddingStore.search` → 应用层 `scoreThreshold` 过滤排序  

### 4.4 两种 Store 实现对比

| 能力 | InMemoryStore（当前） | ElasticsearchStore（目标） |
|------|----------------------|------------------------------|
| 存储结构 | `ConcurrentHashMap<id, Document>` | ES index，`dense_vector` + metadata 字段 |
| 检索算法 | 全表遍历 + **余弦相似度** | ES **kNN**（`numCandidates = max(limit×2, 50)`） |
| 持久化 | 无，重启丢失 | 有，多实例共享索引 |
| 索引维护 | `clear()` 全清 | `ensureIndex()` 自动建 mapping；无 `clear()` |
| 按逻辑文档删 | 无 | 需应用层 `delete_by_query(doc_id)` |
| 客户端 | 无 | `elasticsearch-java` + Rest5Client（**非 JDBC**） |

> README 中「1024 维 ANN」对 InMemory 不准确：实为**线性扫描**，非 HNSW/IVF。

### 4.5 ES 索引 Mapping（`ElasticsearchStore` 自动创建）

| 字段 | 类型 | 用途 |
|------|------|------|
| `id` | keyword | ES `_id`，chunk 级 |
| `doc_id` | keyword | 业务文档 ID（更新/删除粒度） |
| `chunk_id` | keyword | 分块序号 |
| `content` | text（index=false） | ContentBlock JSON |
| `vector` | dense_vector(1024, cosine) | kNN |
| `payload` | text | 自定义 metadata JSON |

建议索引名：`agentscope_kb`（可配置）。

### 4.6 换 Store 时的工程变更点

| 变更 | 说明 |
|------|------|
| `StoreConfiguration` | `store-type: elasticsearch` 时 `ElasticsearchStore.builder()` 单例 Bean，`destroyMethod = close` |
| 去掉 `InMemoryStore.clear()` | 改为 `delete_by_query` on `doc_id` |
| 新增 `ElasticsearchDocMaintenance` | `_count`、`delete_by_query` |
| Health / status | 暴露 ES 连通与文档数 |
| API | 不变（仍走 `Knowledge`），路径可升级为 `/api/v1/kb` |

---

## 五、SimpleKnowledge + ES 技术方案

> **定位**：在 `02-simple-kg-code` 壳子上替换向量库，抽象为**通用知识库**；FAQ 降为可选适配器。  
> **范围**：核心闭环 only，不追求 Hybrid / 多租户 / 评测平台。

### 5.1 目标（Must Have）

| # | 能力 |
|---|------|
| 1 | 持久化向量索引（重启不丢，多实例共享） |
| 2 | 文档入库：文本 → TextReader → addDocuments |
| 3 | 向量检索 REST |
| 4 | RAG 对话（ReActAgent，GENERIC 默认） |
| 5 | 索引状态（ES 连通、index、chunk 数） |
| 6 | 按 `doc_id` 更新（先删后写） |

### 5.2 本阶段不做

Hybrid、Rerank、Query Rewrite；鉴权/限流（仅 metadata 预留）；异步 ETL；PDF/Word；蓝绿索引；流式 SSE；评测门禁。

### 5.3 技术选型

| 层 | 选型 |
|----|------|
| RAG | AgentScope `1.1.0-RC2`，`SimpleKnowledge` |
| 向量库 | `ElasticsearchStore`（extension 内置） |
| ES | 8.12+ / 9.x，`dense_vector` + kNN |
| Embedding | DashScope `text-embedding-v3`，1024 维（须与索引一致） |
| 应用 | Spring Boot 3.4 |

参考示例：`ElasticsearchRAGExample`（agentscope-java advanced）。

### 5.4 目标架构

```mermaid
flowchart TB
    subgraph client["调用方"]
        API[REST / 控制台]
    end

    subgraph app["Spring Boot :8081"]
        ING[IngestService]
        RET[RetrieveService]
        CHAT[ChatService]
        ADP[FaqBootstrapAdapter 可选]
        SK[SimpleKnowledge]
        AGT[ReActAgent]
        ING & RET --> SK
        CHAT --> AGT --> SK
        ADP --> ING
    end

    subgraph ext["外部"]
        DS[DashScope Embed + Chat]
        ES[(Elasticsearch)]
    end

    API --> ING & RET & CHAT
    SK --> DS & ES
```

**与 PoC 差异**：仅换 `VDBStoreBase`；`SimpleKnowledge` / `TextReader` / Agent 绑定方式不变。

### 5.5 文档 ID 与更新策略

```
doc_id   = 业务 ID（如 policy-2024-001、faq-id）
chunk_id = TextReader 产出 "0","1",...
es _id   = Document.getId()，建议 "{doc_id}:{chunk_id}" 或 UUID
```

更新流程：

1. `DELETE BY QUERY` where `doc_id = :docId`（Spring 封装，SDK 无 bulk API）  
2. `TextReader.read` → `knowledge.addDocuments(chunks)`

### 5.6 建议包结构

```
io.agentscope.rag.kb/
├── config/          StoreConfiguration, KnowledgeConfiguration, Properties
├── ingest/          IngestService, FaqBootstrapAdapter
├── retrieve/        RetrieveService
├── chat/            ChatService
├── store/           ElasticsearchDocMaintenance
├── web/             Kb*Controller
└── health/          KbElasticsearchHealthIndicator
```

### 5.7 配置示例

```yaml
agentscope:
  rag:
    simple:
      enabled: true
      store-type: elasticsearch   # memory | elasticsearch
      embedding:
        api-key: ${DASHSCOPE_API_KEY}
        model-name: text-embedding-v3
        dimensions: 1024
      elasticsearch:
        url: ${ES_URL:http://localhost:9200}
        index-name: agentscope_kb
        username: ${ES_USERNAME:}
        password: ${ES_PASSWORD:}
      reader:
        chunk-size: 1024
        split-strategy: PARAGRAPH
        chunk-overlap: 50
      retrieve:
        limit: 5
        score-threshold: 0.35
      faq:
        bootstrap-on-startup: false
        data-location: classpath:faq/faq-items.json
```

`store-type=memory` 保留，供单测与无 ES 环境。

### 5.8 核心 API（`/api/v1/kb`）

| 方法 | 路径 | 功能 |
|------|------|------|
| POST | `/documents` | 入库 `docId`, `text`, 可选 `payload` |
| PUT | `/documents/{docId}` | 覆盖更新 |
| DELETE | `/documents/{docId}` | 按 doc_id 删全部 chunk |
| POST | `/retrieve` | 向量检索 |
| POST | `/chat` | RAG 对话 |
| GET | `/status` | ES 状态 + `_count` |

入库示例：

```json
{
  "docId": "hr-leave-policy-v1",
  "title": "年假制度",
  "text": "员工入职满一年可享受带薪年假……",
  "payload": { "source": "wiki", "category": "HR" }
}
```

### 5.9 时序（检索 / 入库）

**入库**：Client → IngestService → TextReader → SimpleKnowledge（逐 chunk embed）→ ES bulk。

**检索**：Client → `retrieve` → embed query → ES kNN → threshold 过滤。

**对话**：Client → ReActAgent → GENERIC 预检索或 AGENTIC 工具 → 同上 kNN 路径。

### 5.10 FAQ 适配（非主路径）

1. 读 `faq-items.json`  
2. `docId = faq.id`，`text = 分类+问+答`  
3. 走 `IngestService`（与通用文档相同）  
4. `POST /faq/reload` 可保留为：批量 delete + ingest  

### 5.11 本地 ES 部署

```bash
docker run -d --name elasticsearch -p 9200:9200 \
  -e discovery.type=single-node \
  -e xpack.security.enabled=false \
  elasticsearch:9.4.1
```

- 应用：`http://localhost:9200`，无认证则 username/password 为空  
- **勿用** DataGrip JDBC 7.x 连 ES 9.x；用 REST / Kibana  

### 5.12 实施验收（三阶段）

| 阶段 | 工作项 | 验收 |
|------|--------|------|
| P0 | StoreConfiguration + ES yml | 启动连 ES，自动建索引 |
| P1 | IngestService + `/documents` `/retrieve` + delete_by_query | 写入后可检索 |
| P2 | `/chat` + `/status` + FAQ adapter | 重启后数据仍在，对话可答 |

### 5.13 风险

| 风险 | 对策 |
|------|------|
| 重复 POST 同 docId | 强制 docId；更新走 PUT |
| 修改 embedding 维度 | 删索引重建 |
| SDK 无 deleteByDocId | Spring 层 delete_by_query |
| 多实例并发写 | 本阶段单写者；后续加锁/版本 |
| ES 9.x vs 示例 8.12 | 以 kNN REST 为准 |

---

## 六、统一演进路线

将「差距分析」「向量库落点」「ES 方案」合成一条实施线：

```mermaid
flowchart LR
    A[PoC\nInMemory + FAQ] --> B[P0\nElasticsearchStore\n持久化索引]
    B --> C[P1\n通用 KB API\n评测/Metrics]
    C --> D[P2\nHybrid / 多租户\n完整工业级]
```

| 阶段 | 解决差距章节 | 向量库形态 | 关键交付 |
|------|--------------|------------|----------|
| **现状** | §3 全部未满足 | InMemoryStore | `02-simple-kg-code` FAQ PoC |
| **P0** | §3.2 第 1 行 | ElasticsearchStore | `store-type`、ES health、doc_id 删除 |
| **P1** | §3.2 第 3、6、7 行部分 | ES + 黄金集 | `/api/v1/kb`、鉴权、Recall 门禁 |
| **P2** | §3.2 其余 | ES + Hybrid/ETL | 多租户、异步入库、K8s |

**最小投入估计**：P0+P1 约 **2～4 周** 可达「小规模生产可用」（持久化 + 鉴权 + 基础评测）；全面工业级仍依赖 P2 与组织流程。

---

## 七、附录

### 7.1 相关文档与代码

| 资源 | 路径 |
|------|------|
| RAG 调研总览 | [README-RAG.md](README-RAG.md) |
| FAQ PoC 说明 | [02-simple-kg-code/README.md](02-simple-kg-code/README.md) |
| Store 配置入口 | `02-simple-kg-code/.../SimpleKnowledgeConfiguration.java` |
| ES Store 源码 | `agentscope-extensions-rag-simple/.../ElasticsearchStore.java` |
| ES 官方示例 | `ElasticsearchRAGExample.java`（agentscope-java advanced） |
| AgentScope RAG 文档 | https://java.agentscope.io/zh/task/rag.html |

### 7.2 概念对照

| 术语 | 含义 |
|------|------|
| VDBStoreBase | AgentScope 向量库适配接口 |
| SimpleKnowledge | 本地 RAG：Reader + Embed + Store |
| doc_id | 业务文档粒度，对应 ES 字段 `doc_id` |
| chunk | TextReader 分块，对应 ES 一条向量文档 |
| kNN | ES 向量近邻检索，非 JDBC 查询 |

### 7.3 修订记录

| 日期 | 说明 |
|------|------|
| 2026-05-21 | 初版：整合工业级差距、ES 核心方案、向量库落点三篇对话 |
