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

## 环境要求

运行项目前请准备：

1. JDK 17
2. MySQL 8.x
3. Redis
4. PostgreSQL 16，并安装 pgvector 扩展
5. Ollama，并下载项目使用的模型：

```bash
ollama pull qwen2.5:3b
ollama pull nomic-embed-text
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
