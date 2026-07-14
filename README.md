# AI Customer Service

一个基于 Spring Boot 和本地大模型的智能客服示例项目。系统提供流式对话、商品与订单工具调用、知识库检索（RAG）、用户认证以及文档上传和 OCR 处理等能力。

## 功能特性

- 基于 Ollama 的本地大模型对话与 SSE 流式响应
- 商品搜索、库存查询、订单、支付和结算等客服工具
- 基于 PostgreSQL + pgvector 的知识库检索
- MySQL 业务数据持久化与 Redis 会话缓存
- JWT 用户注册、登录和接口鉴权
- PDF、Markdown、文本及图片文档处理
- Tess4J/Tesseract OCR 扫描件识别
- 简单的内置 Web 客户端

## 技术栈

- Java 17
- Spring Boot 4.1.0
- Spring AI 2.0.0
- Ollama
- MySQL + MyBatis-Plus
- Redis
- PostgreSQL + pgvector
- Spring Security + JWT
- Apache PDFBox、Apache Tika、Tess4J

## 核心实现

- **Agent 工具编排：** 封装商品、库存、订单、知识检索、结算和支付 6 类业务工具；其中商品列表、商品详情、商品搜索、库存查询、订单查询和知识检索为 6 项只读查询动作，并支持下单、支付、取消订单和退款等受身份约束的操作。当前实现采用确定性意图路由与大模型 JSON 规划相结合的方式，而不是 Spring AI `@Tool` 注解式 Tool Calling。
- **RAG 检索链路：** 支持 PDF、Markdown 和文本解析，先按约 900 字符、120 字符重叠进行段落切分，再使用 260 Token 分块；通过 Ollama `bge-m3` 生成 1024 维向量，存储到 PGVector，按 `max(20, Top-K × 8)` 召回候选，并融合向量距离、词法重合度和产品名匹配进行精排。
- **权限与数据隔离：** 使用 Spring Security 和 JWT 提取可信用户身份，在向量 Metadata 中记录 `type` 与 `userId`；私有知识检索必须同时匹配 `type=private` 和当前认证用户 ID，公共知识与用户私有文档分别检索。客户端请求体中的 `userId` 不参与授权决策。
- **会话与流式响应：** 使用 Redis 缓存近期会话上下文和 RAG 热点答案，MySQL 持久化聊天消息，通过 SSE 增量返回模型输出。SSE 不会加快模型推理本身，主要用于降低用户感知的首字等待时间并改善流式交互体验。

## RAG 检索评测

2026-07-14 在本地 Ollama `bge-m3` 与 PGVector 上，使用可重复生成的合成压力测试集进行盲检评测。测试集包含 18 个相似型号、54 份商品说明/售后规则/FAQ 文档和 180 条问题；问题包含别名、相邻型号干扰、否定描述、相似参数与跨类别硬负样本。检索时不传入目标分类，只使用相关文件标注计算指标。

| K | Recall@K | Hit Rate@K | Precision@K | MRR@K | NDCG@K | 跨类别噪声率 |
| ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 1 | 82% | 82% | 82% | 0.820 | 0.820 | 0% |
| 3 | 94% | 94% | 31% | 0.880 | 0.900 | 15% |
| 5 | 97% | 97% | 19% | 0.890 | 0.910 | 26% |

以上是启用 10→5 混合精排后的结果。该数据集用于稳定复现参数差异，不等同于真实用户流量；正式上线前仍应使用人工标注的真实业务问答集复测，并分别报告商品说明、售后规则和 FAQ 子集结果。

### 参数对比实验

以下实验固定使用同一份 54 文档、180 问题盲检集和 `bge-m3` 模型。分块大小与重叠度按字符计算；前三组使用 PGVector 原始相似度排序，最后一组从 10 条候选中混合精排出 5 条。每个问题只有一份标注相关文档，因此本组实验的 Recall@5 与 Hit Rate@5 数值相同。

| 方案 | 分块大小 | 重叠度 | Top-K | Recall@5 | Hit Rate@5 | MRR@5 | NDCG@5 |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 基线方案 | 500 | 50 | 5 | 95% | 95% | 0.840 | 0.870 |
| 增大分块 | 800 | 100 | 5 | 95% | 95% | 0.840 | 0.870 |
| 增加召回 | 500 | 50 | 10 | 95% | 95% | 0.840 | 0.870 |
| 加入 Rerank | 500 | 50 | 10→5 | 97% | 97% | 0.890 | 0.910 |

在该数据集上，单独调整字符分块没有产生可测差异，主要因为后续仍会经过 260 Token 的二次切分。把候选数从 5 增加到 10、但继续截取原始相似度前 5 名，也不会改变最终排序；扩大候选池的价值需要由后续精排释放。加入混合 Rerank 后，Recall@5/Hit Rate@5 提升 2 个百分点，MRR@5 提升 0.05，NDCG@5 提升 0.04。

### Embedding 模型对比

在相同的 500/50 分块、原始 Top-5 排序和同一盲检集上，`bge-m3` 相比 `nomic-embed-text` 的结果如下：

| Embedding 模型 | 向量维度 | Recall@5 | Hit Rate@5 | MRR@5 | NDCG@5 |
| --- | ---: | ---: | ---: | ---: | ---: |
| `nomic-embed-text` | 768 | 86% | 86% | 0.580 | 0.650 |
| `bge-m3` | 1024 | 95% | 95% | 0.840 | 0.870 |

模型迁移后使用独立表 `knowledge_embedding_bge_m3`，避免与旧模型的 768 维向量发生维度冲突。原知识文档需要重新上传或执行重新向量化后，才能进入 BGE-M3 检索库。

压力测试集由 `HardRagBenchmark` 确定性生成，评测会自动写入并清理 MySQL 文档记录、PGVector 向量和临时文件，便于重复运行而不污染业务数据。

运行完整 RAG 评测：

```powershell
.\mvnw.cmd '-Drag.eval=true' test
```

## 环境要求

运行项目前请准备：

1. JDK 17
2. MySQL 8.x
3. Redis
4. PostgreSQL 16，并安装 pgvector 扩展
5. Ollama，并下载项目使用的模型：

```bash
ollama pull qwen2.5:3b
ollama pull bge-m3
```

如需 OCR，还需安装 Tesseract，并准备 `chi_sim` 和 `eng` 语言数据。

## 数据库初始化

1. 创建 MySQL 数据库：

```sql
CREATE DATABASE ai_shop DEFAULT CHARACTER SET utf8mb4;
```

2. 执行 [`src/main/resources/sql`](src/main/resources/sql) 目录中的 SQL 文件。
3. 在 PostgreSQL 中创建 `ai_knowledge` 数据库并启用扩展：

```sql
CREATE EXTENSION IF NOT EXISTS vector;
```

## 配置

主要配置位于 [`src/main/resources/application.yml`](src/main/resources/application.yml)。默认服务地址如下：

| 服务 | 默认地址 |
| --- | --- |
| 应用 | `http://localhost:8080` |
| Ollama | `http://localhost:11434` |
| MySQL | `localhost:3306/ai_shop` |
| Redis | `localhost:6379` |
| PostgreSQL | `localhost:5433/ai_knowledge` |

部署或公开运行前，请修改数据库密码和 JWT 密钥，不要在生产环境中使用示例默认值。

## 启动项目

Windows：

```powershell
.\mvnw.cmd spring-boot:run
```

Linux/macOS：

```bash
./mvnw spring-boot:run
```

启动后访问 [http://localhost:8080](http://localhost:8080) 使用内置页面。

## 主要接口

| 功能 | 接口 |
| --- | --- |
| 注册/登录 | `POST /api/auth/register`、`POST /api/auth/login` |
| 模型列表 | `GET /api/models` |
| 创建会话 | `POST /api/sessions` |
| 普通对话 | `POST /api/chat` |
| 流式对话 | `POST /api/chat/stream` |
| 商品查询 | `GET /api/product/list`、`GET /api/product/search` |
| 订单查询 | `GET /api/order/query` |
| 知识库上传/检索 | `POST /api/knowledge/upload`、`POST /api/knowledge/search` |
| 文档处理 | `POST /api/documents/upload` |
| 用户文件 | `POST /api/user-files/upload`、`GET /api/user-files` |

更多请求示例可参考 [`src/main/java/com/example/aicustomerservice/test.http`](src/main/java/com/example/aicustomerservice/test.http)。

## 项目结构

```text
src/main/java/com/example/aicustomerservice
├── config       # 安全、AI 与 Web 配置
├── controller   # 业务 API
├── document     # 文档解析、OCR 与异步处理
├── knowledge    # 知识库和向量检索
├── redis        # 会话与 RAG 缓存
├── service      # 核心业务和智能体编排
└── userfile     # 用户文件管理
```

## 说明

仓库不会提交本地数据库文件、运行日志、构建产物以及打包的 PostgreSQL 工具。知识库示例数据保存在 `data/knowledge`。
