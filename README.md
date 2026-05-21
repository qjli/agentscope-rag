# SimpleKnowledge FAQ RAG（InMemoryStore）

基于 **AgentScope Java `SimpleKnowledge` + `InMemoryStore`** 的工业级初步 FAQ 服务。

## 能力

| 能力 | 说明 |
|------|------|
| FAQ 入库 | 启动时从 `classpath:faq/faq-items.json` 加载，`TextReader` 分块后 `addDocuments` |
| 向量检索 | `POST /api/v1/faq/retrieve` |
| RAG 对话 | `POST /api/v1/faq/chat`（`ReActAgent`，默认 `GENERIC` 模式） |
| 索引管理 | `GET /api/v1/faq/status`、`POST /api/v1/faq/reload`（清空 InMemory 后重建） |
| 运维 | Actuator Health、Swagger、统一异常处理 |

## 配置（application.yml）

```yaml
agentscope:
  rag:
    simple:
      embedding:
        api-key: ${DASHSCOPE_API_KEY:sk-your-dashscope-api-key}
        dimensions: 1024
      faq:
        data-location: classpath:faq/faq-items.json
  agent:
    rag-mode: GENERIC   # FAQ 推荐：每问自动检索
```

## 启动

```bash
export DASHSCOPE_API_KEY=sk-...
cd 02-simple-kg-code
mvn spring-boot:run
```

- 端口：**8081**（与 `01-code` 百炼服务 8080 区分）
- Swagger: http://localhost:8081/swagger-ui.html

占位 API Key 时：启动跳过 FAQ 入库，健康检查为 `OUT_OF_SERVICE`；配置真实 Key 后调用：

```bash
curl -X POST http://localhost:8081/api/v1/faq/reload
```

## API 示例

**检索**

```bash
curl -s http://localhost:8081/api/v1/faq/retrieve \
  -H 'Content-Type: application/json' \
  -d '{"query":"如何退款","limit":3,"scoreThreshold":0.35}'
```

**对话**

```bash
curl -s http://localhost:8081/api/v1/faq/chat \
  -H 'Content-Type: application/json' \
  -d '{"message":"订单多久可以退款？"}'
```

## 扩展 FAQ

编辑 `src/main/resources/faq/faq-items.json`，执行 `POST /api/v1/faq/reload`。

## 生产注意

- `InMemoryStore` **仅适合 PoC/单实例**；重启后需重新 `reload`，多副本不共享索引。
- 生产请替换为 `QdrantStore` / `PgVectorStore`（见 [README-RAG.md](../README-RAG.md)）。

## 参考

- [AgentScope RAG 文档](https://java.agentscope.io/zh/task/rag.html)
- [../README-RAG.md](../README-RAG.md)
