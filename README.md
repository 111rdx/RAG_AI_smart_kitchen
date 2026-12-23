# 码上 AI · 智能饮食助手

**面向饮食场景的 Java AI 应用：大模型对话、食物图像识别与 RAG 私人知识库问答。**

本仓库是码上智厨的服务端，首页重点展示 **阮冬旭（Git 提交账号：`ruand`）负责的 AI 板块**及后续 RAG 完善内容。通过 Spring AI 接入本地与云端模型，把模型调用与资料检索、用户身份、业务记录及异常处理结合起来。

> **贡献说明**：这是团队协作项目。我主要参与 AI 模块的开发与维护，包括模型接入、流式对话、食物识别、知识库问答及相关管理接口。社区、菜谱等其他业务由团队协作完成；基础管理能力来源于若依。完整贡献范围可结合提交历史查看。

[AI 核心能力](#ai-核心能力) · [RAG 架构](#rag-架构与实现) · [代码导航](#ai-代码导航) · [运行准备](#运行准备) · [接口演示](#接口演示) · [测试与边界](#测试与功能边界)

## AI 核心能力

| 能力 | 已实现内容 | 对应工程实践 |
| --- | --- | --- |
| **模型接入与配置** | Ollama 与 OpenAI 兼容接口；按聊天、识图类型选择启用模型；配置系统提示词及生成参数 | `ChatModelFactory` 统一构建模型客户端，减少业务层对提供商的依赖 |
| **流式智能对话** | 逐段返回生成内容；记录用户问题、模型名称和回复；管理端查询与标记日志 | Spring AI `ChatClient`、Reactor `Flux`、SSE 与数据库日志 |
| **食物图像识别** | 上传食物图片，生成食物名称、热量、蛋白质、脂肪、碳水等估算结果；保存识别历史 | 多模态输入、JSON 结果解析、识别记录及管理接口 |
| **RAG 知识库问答** | TXT、Markdown、文本 PDF、DOCX 入库；用户范围检索；附来源的同步和流式回答 | 文档解析、结构优先切片、独立 Embedding、ES 混合检索与引用编号检查 |
| **模型管理接口** | 配置新增、编辑、启用、连接测试与 Prompt 试跑 | 模型配置与业务功能分离，便于切换模型和联调 |

图像中的热量与营养信息由模型估算，不是经过称重的精确测量；饮食资料问答不替代医疗诊断。

## RAG 架构与实现

RAG 用检索到的资料补充模型上下文。该模块重点处理三个问题：**资料怎么入库、证据怎么选、答案怎么追溯**。

```mermaid
flowchart TB
    subgraph Ingest[资料入库]
        A[TXT / MD / 文本 PDF / DOCX] --> B[解析标题与页码]
        B --> C[结构优先切片与重叠]
        C --> D[独立 Embedding 服务]
        D --> E[(Elasticsearch 片段与向量)]
        E --> F[(MySQL 发布状态与有效版本)]
    end
    subgraph Query[在线问答]
        Q[问题与已认证用户身份] --> K[BM25 关键词召回]
        Q --> V[问题向量化与 kNN 召回]
        K --> R[RRF 排名融合]
        V --> R
        R --> P[MySQL 归属与状态及版本复核]
        P --> S[可选 HTTP 重排]
        S --> T[Top K 与上下文预算]
        T --> G[聊天模型生成]
        G --> O[SSE 输出与引用编号检查]
    end
    E -. 检索 .-> K
    E -. 检索 .-> V
    F -. 复核 .-> P
```

图中分支表达两种检索路径；当前混合检索实现按顺序执行，并非并行召回。

### 1. 混合检索与可选重排

- **BM25**：对标题、小标题、正文检索，适合名称、术语等词项匹配。
- **向量检索**：通过独立 Embedding 表达问题与资料，补充同义改写的语义匹配。
- **RRF 融合**：按名次贡献 `1 / (c + rank)` 合并结果，避免直接叠加不同量纲的原始分数，并按片段 ID 去重。
- **可选重排**：通过 HTTP 重排服务返回候选分数；验证候选索引、数量与数值后排序。默认关闭，实际模型由部署配置决定。
- **诊断输出**：支持 `LIKE`、`BM25`、`VECTOR`、`HYBRID` 四种模式，返回候选、来源、配置与分阶段耗时，便于定位检索问题。

### 2. 文档切片与嵌入校验

- PDFBox 提取文本 PDF，POI 解析 DOCX；尽量保留 PDF 页码和文档标题信息。
- 支持固定长度、结构优先两种切分；默认按 **500 个 Unicode code point、重叠 80** 切分，窗口内优先在句段边界结束。
- Embedding 响应检查数量、维度、有限数值与非零向量；OpenAI 风格批量响应按 `index` 恢复顺序。
- 默认嵌入配置为 Ollama `bge-m3`、1024 维，是可调整的实验起点；聊天模型与嵌入模型分别配置。

### 3. 用户隔离与版本发布

ES 查询先按用户过滤，再通过 MySQL 校验归属、发布状态和当前文档批次，排除删除文档与过期片段。

模型、维度、前缀、分词器和切分设置共同生成配置指纹，进入不同物理索引。重建时先写新批次，再条件更新有效版本；失败批次尽力清理，避免把未完成结果发布给查询侧。

### 4. 可恢复的异步向量入库

异步任务使用 **MySQL 任务表 + RabbitMQ**，默认关闭，配置后启用。

```text
文档与任务同事务保存 → 定时投递 → 条件更新领取任务 → 后台向量化与索引
                                      ↓
                           租约心跳 / 过期恢复 / 有限重试
                                      ↓
                        校验执行令牌与租约 → 发布版本并结束任务
```

任务行兼作 Outbox，消息发送失败后仍可重新投递；状态与尝试轮次用于拦截重复或旧消息；发布前在短事务中检查执行令牌与租约，阻止过期执行者发布。

**当前文件解析仍在 HTTP 请求中完成，后台处理的是向量化与索引；该方案不等于跨 MySQL 与 ES 的原子事务。**

### 5. 来源引用与效果评测

- 无可用来源时直接返回资料不足，不调用生成模型。
- 为来源分配 `[S1]` 等编号，提示模型保留适用条件与单位；`CitationGuard` 检查缺失或未知引用编号。
- 结构化 SSE 提供 `sources`、`retrieval`、`delta`、`done`、`error` 事件，客户端可区分来源、增量文本与最终结果。
- `RagEvaluator` 支持固定标签问题集，计算 **Hit@K、Recall@K、MRR@K、二值相关性 nDCG@K** 和耗时，用于对比检索策略。

引用编号合法仅说明编号存在，不能证明结论被资料支持。评测器不自动判断答案正确性；仓库不宣称未经实测的准确率提升或吞吐量。

## AI 代码导航

建议先读接口与服务编排，再进入检索和任务细节。

| 关注点 | 代码入口 |
| --- | --- |
| 模型工厂 | [ChatModelFactory.java](ruoyi-kitchen/src/main/java/com/ruoyi/service/ChatModelFactory.java) |
| 流式对话与日志 | [AiChatServiceImpl.java](ruoyi-kitchen/src/main/java/com/ruoyi/service/impl/AiChatServiceImpl.java) |
| 食物识别与结构化结果 | [AiImageController.java](ruoyi-kitchen/src/main/java/com/ruoyi/user_controller/AiImageController.java) |
| 模型配置管理 | [AiModelConfigController.java](ruoyi-kitchen/src/main/java/com/ruoyi/manage_controller/AiModelConfigController.java) |
| RAG 接口 | [AiRagController.java](ruoyi-kitchen/src/main/java/com/ruoyi/user_controller/AiRagController.java) |
| 入库与回答编排 | [RagServiceImpl.java](ruoyi-kitchen/src/main/java/com/ruoyi/service/impl/RagServiceImpl.java) |
| 文档解析与切片 | [DocumentParser.java](ruoyi-kitchen/src/main/java/com/ruoyi/rag/DocumentParser.java) · [DocumentChunker.java](ruoyi-kitchen/src/main/java/com/ruoyi/rag/DocumentChunker.java) |
| 嵌入与配置指纹 | [RagEmbeddingService.java](ruoyi-kitchen/src/main/java/com/ruoyi/rag/RagEmbeddingService.java) |
| ES 索引与文本及向量查询 | [RagIndexService.java](ruoyi-kitchen/src/main/java/com/ruoyi/rag/RagIndexService.java) |
| 检索编排与权限复核 | [RagRetriever.java](ruoyi-kitchen/src/main/java/com/ruoyi/rag/RagRetriever.java) |
| 融合与重排 | [RankFusion.java](ruoyi-kitchen/src/main/java/com/ruoyi/rag/RankFusion.java) · [RagReranker.java](ruoyi-kitchen/src/main/java/com/ruoyi/rag/RagReranker.java) |
| 异步任务与发布保护 | [RagIngestJobs.java](ruoyi-kitchen/src/main/java/com/ruoyi/rag/RagIngestJobs.java) |
| 引用检查与检索指标 | [CitationGuard.java](ruoyi-kitchen/src/main/java/com/ruoyi/rag/CitationGuard.java) · [RagEvaluator.java](ruoyi-kitchen/src/main/java/com/ruoyi/rag/RagEvaluator.java) |
| 默认配置 | [RagProperties.java](ruoyi-kitchen/src/main/java/com/ruoyi/rag/RagProperties.java) |

## 技术栈

| 层次 | 技术 |
| --- | --- |
| 后端与持久化 | Java 17、Spring Boot 3、MyBatis / MyBatis-Plus、MySQL |
| AI 模型调用 | Spring AI 1.0.0-M6、Ollama、OpenAI 兼容 API |
| 检索与文档处理 | Elasticsearch 8、BM25、kNN、RRF、PDFBox、Apache POI |
| 流式与后台任务 | Reactor、SSE、RabbitMQ、Spring 定时调度 |
| 基础设施与验证 | Redis、Spring Security、JUnit、Mockito、Testcontainers |

Redis 是项目基础设施之一，当前 RAG 没有实现答案缓存。使用 Spring AI 不意味着已经接入 Function Calling。

## 运行准备

### 本地供应链演示

1. 在 Navicat 的本地 MySQL 8 连接中以 UTF-8 运行 [supply_qa_local.sql](sql/supply_qa_local.sql)，刷新连接即可看到 `supply_qa`。首次运行请使用全新库，同名库已有业务表时请先核对。脚本包含若依登录、定时任务、RAG 和供应链数据，不包含远程社区业务库。不要对该演示库再执行带删表语句的基础脚本。
2. 在项目根目录把 [supply-local.properties.example](supply-local.properties.example) 复制为 `supply-local.properties`，填入本机 MySQL 的用户名和密码。实际文件由 Git 忽略。以项目根目录为启动工作目录，或在 IDEA 设置 `MYSQL_USERNAME`、`MYSQL_PASSWORD` 和 `MYSQL_PORT`。默认开发连接为 `127.0.0.1:3306/supply_qa`，可用 `MYSQL_URL` 覆盖。若之前设置过 `SPRING_DATASOURCE_DRUID_MASTER_*` 或命令行数据源参数，请清除这些覆盖。
3. 确认 Redis 可用，默认地址为 `localhost:6379`。端口不同可设置 `SPRING_DATA_REDIS_PORT`。启动 dev 后端（端口 `11396`），在相邻的 `ms_stu_pro396_admin` 运行 `npm run dev`。演示模式登录后进入 `/supply/analysis`，资料入库入口为 `/rag/documents`。演示账号仅用于本机，勿公开部署。演示中的文档不包含外部向量索引，使用真实向量检索前请重新索引。
4. 运行 [supply_qa_check.sql](sql/supply_qa_check.sql) 可查看当前目录、原料、配方明细和历史申请。演示库预置 50 种原料、15 种半成品和 30 道菜。已归档的演示轮次不会出现在当前审批列表中。

#### 何时需要原业务表

供应链使用 `sc_*` 表，原料、半成品和菜品配方保存在 `sc_catalog_version.catalog_json`，无需导入社区菜谱。RAG 使用 `rag_document`、`rag_ingest_task` 和 `ai_model_config`。两者共用若依账号与权限。演示库已提供这些表。

原运营仪表盘还需要 `ms_recipe`、`ms_feed`、`ms_content_report`、`ms_feedback`、`ai_chat_log` 和 `food_recognition`。要使用原项目，请在完整业务库的独立副本上跑迁移，并在前端 `.env.development.local` 设置 `VITE_APP_SUPPLY_DEMO=false` 后重启。生产构建默认保留原仪表盘。供应链迁移只创建 4 张 `sc_*` 表，不会同步历史菜谱、聊天记录或用户数据。

### 完整项目环境

这是一套需要数据库、检索服务与模型配置的完整服务端，不是下载后免配置运行的独立演示。

1. **准备环境**：JDK 17、Maven、MySQL、Redis；RAG 使用 Elasticsearch 8 与独立嵌入服务。完整项目其他业务也使用 RabbitMQ；RAG 异步模式需额外启用。
2. **准备业务数据库**：按现有环境准备若依与饮食业务表，核对模型配置、对话日志、食物识别表结构；`sql/` 中若依基础脚本不等于完整业务库。配置本地数据库连接、Redis、RabbitMQ、ES 和文件存储路径，不使用原团队环境凭据。
3. **升级 RAG 表结构**：在目标业务数据库先备份，再执行 [rag_pipeline_migration.sql](sql/rag_pipeline_migration.sql)，创建任务表并补充文档版本和解析结构字段。
4. **准备模型**：在模型管理接口中配置、启用“聊天模型”；识图功能另需支持图片输入的“识图模型”。嵌入服务独立配置，Ollama 默认请求 `POST /api/embed`；需自行下载模型并验证兼容性。
5. **配置检索参数**：默认中文分词器为 `smartcn`，ES 需有对应插件；无插件时显式设置 `RAG_ANALYZER=standard`，中文效果需另测。
6. **编译启动**：使用下面命令打包，在本地完成配置后启动；默认端口 `11396`，默认 profile 为 `dev`。

```powershell
mvn -pl ruoyi-admin -am package -DskipTests
java -jar ruoyi-admin/target/ruoyi-admin.jar
```

接口文档路径为 `/swagger-ui.html`，以实际部署的地址与访问权限为准。

### RAG 常用配置

可通过环境变量覆盖 `ruoyi-admin/src/main/resources/application.yml` 中的配置。

| 环境变量 | 默认值 | 用途 |
| --- | --- | --- |
| `RAG_MODE` | `HYBRID` | 检索模式 |
| `RAG_SPLIT_MODE` | `STRUCTURE` | 结构优先切分 |
| `RAG_CHUNK_SIZE` / `RAG_CHUNK_OVERLAP` | `500` / `80` | 片段长度与重叠，单位为 code point |
| `RAG_CANDIDATE_K` / `RAG_TOP_K` | `30` / `5` | 候选和最终 hit 数量；实际来源另受预算限制 |
| `RAG_CONTEXT_CHARS` | `8000` | 上下文字符预算，不是精确 token 预算 |
| `RAG_EMBEDDING_PROVIDER` | `ollama` | 支持 `ollama`、`openai` |
| `RAG_EMBEDDING_MODEL` / `RAG_EMBEDDING_DIMENSIONS` | `bge-m3` / `1024` | 模型与向量维度，必须匹配 |
| `RAG_EMBEDDING_URL` | 本地 Ollama `/api/embed` | 切换 OpenAI 风格服务时填完整 embeddings URL |
| `RAG_EMBEDDING_API_KEY` | 空 | 通过环境配置服务密钥 |
| `RAG_RERANK_ENABLED` | `false` | 重排开关，启用需填写服务 URL、模型与必要密钥 |
| `RAG_INGEST_ENABLED` | `false` | 后台向量入库开关 |

换嵌入模型或切分配置会进入新索引，需要重新索引已有文档；当前没有自动零停机迁移流程。默认值用于实验起步，不代表已验证的最佳配置。

## 接口演示

RAG 接口使用 **App 用户登录令牌**，请求头为 `Authorization: Bearer <token>`。以下按 PowerShell 编写，在本地准备好服务、模型和登录令牌后运行。

```powershell
$base = 'http://localhost:11396'
$headers = @{ Authorization = "Bearer $env:APP_TOKEN" }

# 1. 上传一段示例资料；真实场景换成自己的文档。
$body = @{
    title = '演示资料'
    content = '本资料仅用于检索测试。演示食谱A每份使用燕麦30克。'
} | ConvertTo-Json

Invoke-RestMethod -Method Post -Uri "$base/aiRag/documents/text" `
    -Headers $headers -ContentType 'application/json; charset=utf-8' `
    -Body ([System.Text.Encoding]::UTF8.GetBytes($body))

# 2. 单独观察检索结果，不调用聊天模型。
$query = [uri]::EscapeDataString('演示食谱A每份使用多少燕麦？')
Invoke-RestMethod -Method Get `
    -Uri "$base/aiRag/retrieve?query=$query&mode=HYBRID&rerank=false" -Headers $headers

# 3. 生成带来源的答案。
Invoke-RestMethod -Method Post -Uri "$base/aiRag/answer?question=$query" -Headers $headers
```

流式客户端使用 `POST /aiRag/events`，JSON 请求体为 `{"question":"演示食谱A每份使用多少燕麦？"}`。服务依次发送来源、检索诊断与增量文本；收到 `done` 才视为完成，若最终收到 `error`，此前文本未经最终确认。

### 主要入口

| 模块 | 方法与路径 | 功能 |
| --- | --- | --- |
| 对话 | `GET /aiChat/stream?message=...` | 普通对话流 |
| 识图 | `POST /aiImage/recognize` | multipart `file` 食物识别 |
| 识图 | `POST /aiImage/recognize-stream` | 流式识图 |
| 模型管理 | `/aiModel` 下的配置与测试接口 | 按管理端权限访问 |
| RAG | `POST /aiRag/documents/file` | multipart `file` 文档入库 |
| RAG | `POST /aiRag/documents/text` | JSON 文本入库 |
| RAG | `GET /aiRag/retrieve` | 模式对照与检索诊断 |
| RAG | `POST /aiRag/answer` | 带来源同步回答，问题为请求参数 |
| RAG | `POST /aiRag/events` | JSON 问题，结构化 SSE |
| RAG | `POST /aiRag/evaluate` | 固定标签检索评测 |
| 异步 RAG | `POST /aiRag/tasks/file`、`POST /aiRag/tasks/text` | 创建后台向量入库任务，需启用 |
| 异步 RAG | `GET /aiRag/tasks/{id}` | 查询自己的任务状态 |

## 测试与功能边界

### 测试入口

```powershell
# 单元测试及本地 HTTP 契约测试
mvn -pl ruoyi-admin -am test

# ES 集成测试，需要可用 Docker
mvn -pl ruoyi-admin -am verify -Pes-it
```

[测试代码](ruoyi-kitchen/src/test/java/com/ruoyi/rag)覆盖 Unicode 切片、RRF 去重与排序、引用编号、评测指标、嵌入和重排响应契约、过期版本过滤、重复消息与租约发布保护等。ES 集成测试通过 Testcontainers 使用独立实例，无 Docker 时跳过。

测试代码覆盖不等于真实服务与业务质量已经验证。模型兼容性、中文召回效果、真实延迟与资源消耗需要结合自己的环境和标注集实测。

### 当前边界与后续方向

| 当前边界 | 后续方向 |
| --- | --- |
| 当前为固定编排的 RAG，没有 Function Calling 或自主工具执行循环 | 将知识检索封装成受权限约束的工具，评估工具调用收益 |
| 扫描 PDF 不支持 OCR，复杂表格仅保留部分结构 | 增加 OCR 与更完整的表格解析 |
| 混合检索顺序执行，一路失败没有自动单路降级 | 评估受控并行、超时与降级策略 |
| 引用编号检查不能验证每句结论的事实依据 | 建立人工答案评审与证据支持评测 |
| 无来源才直接拒答；非空向量候选仍可能不相关 | 针对模型与真实无答案样本校准拒答策略 |
| 文件解析仍同步，失败批次尽力清理 | 评估原文件可靠存储、后台解析与孤立索引清理 |

## 团队协作与开源来源

- **个人侧重点**：AI 模型接入、对话与识图、知识库问答，以及相关接口、日志管理和 RAG 工程完善。
- **团队协作**：保留原始提交历史；其他业务模块与通用功能不作为个人独立完成的成果。
- **基础框架**：使用若依相关基础能力，感谢 [RuoYi-Vue](https://gitee.com/y_project/RuoYi-Vue) 与社区贡献者。
- **许可证**：保留仓库中的 [LICENSE](LICENSE) 及原版权声明；第三方组件按各自许可证使用。
