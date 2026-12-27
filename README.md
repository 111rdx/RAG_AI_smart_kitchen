# 膳链智审——餐饮供应链原料替代与配方审查系统

**常用调味酱断供，换一个品牌会影响哪些菜和门店？** 采购可以在这里查库存、比较每克成本，研发可以沿配方找到受影响的菜品，核对两份规格书，再决定是否批准替代。

在初始示例中，用 `MAT-002` 替换 `MAT-001`，单位成本下降 **11.11%**，但每 100 克的钠含量从 2,800 mg 增至 3,200 mg。系统追踪到 **3 种半成品、4 道菜和 3 家门店**，给出“需人工复核”。如果换成含新增小麦过敏原的 `MAT-003`，系统会禁止申请。

[本地启动](#本地启动) · [演示流程](#演示流程) · [分析与审批](#分析与审批) · [接口与工具](#接口与工具) · [数据与原业务表](#数据与原业务表) · [RAG 技术说明](docs/rag-reference.md) · [AI 评测中心](docs/supply-evaluation-center.md)

## 工作方式

```mermaid
flowchart TD
    A[原料断供或换供应商] --> B[筛选同类同单位的候选]
    B --> C[比较规格、库存和单位成本]
    B --> D[沿半成品追踪菜品和在售门店]
    E[本人已发布的两份规格书] --> F[分别检索原文和出处]
    C --> G[替代分析报告]
    D --> G
    F -. 提交需双侧证据 .-> G
    G --> H{有阻断项吗}
    H -->|有| I[核对缺失资料或更换候选]
    H -->|无| J[核对双侧证据并申请替代]
    J --> K[采购审核]
    K --> L[研发由另一账号审核]
    L --> M[复核变更并发布新版本]
```

- **影响范围**由 Java 根据部门目录中的配方关系计算。系统沿用料关系反向查找半成品、菜品和门店，保留不同路径并去重汇总，保存目录时检查循环引用。
- **风险和成本**由结构化字段计算。模型可以起草复核意见，无法修改规则结果、批准申请或发布配方。
- **规格书证据**由 RAG 检索。原料和候选分别按当前用户、所选文档和已发布版本检索，每侧最多展示 3 条原文。检索服务不可用时可回退到所选文档的本地文本匹配。只有双方都有可引用原文时才会生成草稿。系统检查引用编号和双方覆盖情况，使用者仍需核对引用内容与规格版本。
- **库存和报价**取自当前目录快照。库存检查只覆盖直接配方中最大的单批用量。系统未对接实时采购和库存系统，不会汇总门店订单、下采购单或扣库存。

## 本地启动

后端使用 JDK 17、Maven、MySQL 8 和 Redis。管理端是单独的 Vue 3 仓库 `ms_stu_pro396_admin`。本次改造已合并到两个仓库的 `main` 分支。服务端目录中的 `ruoyi-ui` 不包含本次改造。

### 1. 初始化本地数据库

在 Navicat 连接到本机 MySQL，确认实例和端口后，以 UTF-8 执行 [supply_qa_local.sql](sql/supply_qa_local.sql)。脚本创建 `supply_qa`，仅在空库中写入示例数据。已有同名业务库时请另外准备独立实例。请勿再对演示库执行带删表操作的基础脚本。

运行 [supply_qa_check.sql](sql/supply_qa_check.sql) 核对端口、目录版本、配方明细和历史审批。初始目录包含 50 种原料、15 种半成品、30 道菜和 5 家门店。演示账号 `qa_ops` 有 50 份示例规格书，覆盖 `MAT-001` 至 `MAT-050`。

已有本地演示库可运行 [补齐规格书](sql/supply_qa_specs.sql)。脚本只在研发部门的演示目录内补充缺少的 V1.0 文本，不修改已有文档、绑定或审批。示例来自原料目录，仅供测试，不能作为实物检测依据。可用 `MAT-003` 测试小麦过敏原，`MAT-005` 测试钠含量缺失。SQL 不生成向量，替代分析可回退到文本匹配。使用混合检索时请先在“资料入库”重建所需文档的索引，再确认绑定。

### 2. 配置并启动后端

先用 `java -version` 和 `mvn -version` 确认两者都使用 JDK 17。在项目根目录将 [supply-local.properties.example](supply-local.properties.example) 复制为 `supply-local.properties`，填入本机 MySQL 账号与密码。实际配置文件已由 Git 忽略。默认开发连接为 `127.0.0.1:3306/supply_qa`，Redis 默认为 `localhost:6379`。

| 设置 | 用途 |
| --- | --- |
| `MYSQL_USERNAME`、`MYSQL_PASSWORD`、`MYSQL_PORT` | 本机 MySQL 连接参数 |
| `MYSQL_URL` | 覆盖整个 JDBC 地址，适用于自定义库名或主机 |
| `SPRING_DATA_REDIS_PORT` | 覆盖 Redis 端口 |

从项目根目录启动。下例使用 PowerShell，在只演示目录、规则、审批和预置规格书时关闭旧菜谱索引与消息监听，使用本地文本检索。

```powershell
$env:SEARCH_ELASTICSEARCH_ENABLED = "false"
$env:SPRING_RABBITMQ_LISTENER_SIMPLE_AUTO_STARTUP = "false"
$env:RAG_MODE = "LIKE"
$env:RAG_RERANK_ENABLED = "false"
mvn -pl ruoyi-admin -am package
java -jar ruoyi-admin/target/ruoyi-admin.jar --spring.profiles.active=dev
```

后端默认端口为 `11396`。如实际连接了其他库，检查启动参数和 `SPRING_DATASOURCE_DRUID_MASTER_*` 变量。上述设置限当前终端，完整检索环境请另开终端并按 [RAG 配置说明](docs/rag-reference.md#rag-常用配置) 准备 Elasticsearch、嵌入服务和聊天模型。启用异步入库还需 RabbitMQ。演示 SQL 不包含向量索引，新文档入库或重建索引需要相应服务。

### 3. 启动前端

在管理端仓库运行 `npm install`，再运行 `npm run dev`。打开 Vite 输出的地址，登录后进入“原料替代分析”。前端开发代理将 `/dev-api` 转发至 `http://localhost:11396`。演示账号仅用于本机开发，不要将演示库部署到公网。

## 演示账号与权限

以下登录信息对应 `sql/supply_qa_local.sql` 初始化的本地演示库。两个账号均属于研发部门（部门编号 `103`）。这是已公开的演示密码，只用于本地试用。若账号已在系统中改过密码，应使用修改后的密码。

| 账号 | 初始密码 | 初始角色 | 供应链操作范围 |
| --- | --- | --- | --- |
| `qa_ops` | `local-Supply-927!` | 超级管理员 `admin` | 查看、编辑目录、申请替代、采购审核、研发审核、发布。演示中负责申请、采购审核和发布。 |
| `qa_rd` | `local-Supply-927!` | 普通角色 `common`、供应链研发 `supply_rd` | 查看目录、分析、问答、评测，查看本部门申请并完成研发审核。初始配置没有编辑目录、申请、采购审核或发布权限。 |

### 六种供应链权限

角色标识用于后台“系统管理 → 角色管理”中的“权限字符”字段。也可以通过菜单权限授予对应的权限标识。权限从当前登录身份读取，角色须启用，用户须分配所属部门。

| 权限 | 角色标识 | 权限标识 | 可执行操作 |
| --- | --- | --- | --- |
| 查看 `VIEW` | `supply_view` | `supply:view` | 查看部门目录、运行分析、问答和评测 |
| 编辑 `EDIT` | `supply_edit` | `supply:edit` | 维护原料、库存、报价及配方目录，导入目录和管理示例数据 |
| 申请 `APPLY` | `supply_apply` | `supply:apply` | 对无阻断项的分析结果提交替代申请 |
| 采购审核 `PURCHASE` | `supply_purchase` | `supply:purchase` | 在待采购审核阶段通过或驳回申请 |
| 研发审核 `RD` | `supply_rd` | `supply:rd` | 在待研发审核阶段通过或驳回申请 |
| 发布 `PUBLISH` | `supply_publish` | `supply:publish` | 在待发布阶段发布配方新版本或退回申请 |

拥有上述任一供应链权限即可访问只读查询，修改、申请和审批分别检查对应操作权限。采购、研发、发布岗位可查看本部门申请，其他岗位只查看本人申请。新增角色不会自动分配给用户，须在“系统管理 → 用户管理”分配角色，退出后重新登录。

### 审批阶段与账号切换

| 申请阶段 | 演示账号 | 下一步 |
| --- | --- | --- |
| 分析后申请 | `qa_ops` | 点击“申请替代”，填写说明并提交 |
| 待采购审核 `PURCHASE` | `qa_ops` | 填写采购意见，点击“采购通过” |
| 待研发审核 `RD` | `qa_rd` | 填写研发意见，点击“研发通过” |
| 待发布 `APPROVED` | `qa_ops` | 点击“发布新版本”并确认 |
| 已发布 `PUBLISHED` 或已驳回 `REJECTED` | 有查看权限的账号 | 查看记录，不能重复审批 |

采购与研发必须由两个不同账号审核，管理员同样受此限制。若页面提示“当前账号没有此阶段的操作权限”，先核对申请状态，再切换到对应账号。若提示采购和研发须由不同账号审核，请交给另一位具备研发权限的人员。

50 份预置规格书属于 `qa_ops`，`qa_rd` 无法在个人文档列表中选取这些资料，但可以查看已提交申请快照中的证据。供应链目录按部门共享，RAG 文档按个人账号隔离。

## 多工具 Agent 与规格书绑定

1. 运行本机 Ollama，准备 `qwen3.5:2b` 和 `bge-m3`。Agent 默认访问 `http://127.0.0.1:11434/api/chat`，可用 `SUPPLY_AGENT_URL`、`SUPPLY_AGENT_MODEL` 和 `SUPPLY_AGENT_TIMEOUT_SECONDS` 修改。需要支持 JSON Schema 和 `think=false` 的 Ollama 模型。复核草稿与 Agent 规划分开。未配置活动聊天模型且默认 Ollama 使用 qwen3.5 时，模型只选择双方相关原句，服务端核对归属并拼接原文，复核重点取自规则。其他聊天模型仍使用原生成路径，引用校验无法证明内容正确。
2. 完整检索使用 Elasticsearch 和 BGE-M3。设置 `SEARCH_ELASTICSEARCH_ENABLED=true`、`RAG_MODE=HYBRID`，默认分词器需要 smartcn。只运行同步入库时可以关闭 RabbitMQ 监听并设 `RAG_INGEST_ENABLED=false`。要使用异步入库，请准备 RabbitMQ 和对应虚拟主机，打开监听并设 `RAG_INGEST_ENABLED=true`。演示库缺少旧菜谱表 `ms_recipe`，启动时旧菜谱索引初始化可能报警。请用 RAG 工作台的检索诊断确认当前索引和向量结果。
3. 用 `qa_ops` 在资料入库页查看 A、B 两份示例规格书，若没有索引片段则重建索引。在原料替代分析页选择 `MAT-001` 和 `MAT-002`，分别选择 A、B 规格书，核对供应商后点击“确认绑定”。系统检查个人文档归属、发布批次和正文中的独立编码、规格版本。供应商由人核对，绑定时取目录中的值。重新索引或规格换版后须重新确认。未绑定也可预览规则结果。
4. 进入供应链问答，选择“Agent 多工具”，输入“MAT-002 库存和报价是多少？”或“MAT-001 断供，能用 MAT-002 替代吗？哪些门店受影响？”。展开工具记录和引用。模型不可用时，可手动切换规则查询。
5. 进入 **AI 评测中心**，先跑 5 题或完整 50 题。初始演示目录只给前两种原料绑定示例资料。目录变化后可保留业务数据，按当前版本自建题库。预检会说明哪些题因目录或绑定不符而跳过。

### 执行边界

- 服务端先按目录解析原料和明确的替代方向，无法确定时要求澄清。模型根据问题、允许的操作和已有结果选择下一步。操作和参数由枚举约束，服务端再次检查，明确需求已满足就停止。单次最多 8 次工具调用，默认 90 秒，最多 4 个并发任务。
- Agent 与 MCP 共用目录查询和分析逻辑，Agent 额外提供 `compare` 和 `specification`。替代问题强制核对双方资料与规则。记录区分模型选择 `MODEL`、系统复核 `GUARD`，不展示内部推理。模型不接收规格书原文，回答由工具结果拼成。启用第三方服务前请评估问题、查询摘要与业务数据的传输范围。
- 库存和报价来自部门快照。候选仍按结构化规则筛选。Agent 没有提交、审批、发布工具。点击“前往替代分析”可带入编码，重新分析后由人确认提交。更换绑定会使原引用不匹配的待审申请失效，旧版无双侧证据的待审单需驳回后重新申请。
- 50 题是开发回归集。按业务结果、工具参数、引用或澄清判定，缺少绑定时正确转人工可算答对，工具本身仍记失败。风险题只核验方向、风险等级与指定原因。模型工具命中按实际模型选择次数计算，系统补查不计入。不能据此推断生产准确率或生成内容的事实正确性。

## 演示流程

1. 使用 `qa_ops` 进入 **供应链问答**，输入“MAT-001 断供，能用 MAT-002 替代吗？哪些门店受影响？”核对湖滨店、西城店和科创园店。可切换规则与 Agent 两种模式，只读查询不会产生申请。
2. 打开 **原料替代分析**，选择 `MAT-001` 和 `MAT-002`。打开“检索个人规格书”，分别选择 A、B 品牌的示例规格书并确认绑定。首次运行可关闭“生成 AI 复核草稿”，点击“开始分析”。
3. 核对影响路径、钠含量差异、单位成本与引用原文。也可在下拉框手动选择 `MAT-003`，观察新增小麦过敏原如何阻断提交。
4. 重新分析 `MAT-001 → MAT-002`，点击“申请替代”。使用 `qa_ops` 在 **变更审批** 中完成采购审核，换用 `qa_rd` 完成研发审核，最后由 `qa_ops` 发布。
5. 在 **原料与配方** 查看直接使用原料的 `PREP-01`、`PREP-02`。发布会改变部门目录。若只希望验证示例结果，可在 **AI 评测中心 → 业务规则评测** 运行固定示例基准，无需提交或发布。

## 分析与审批

候选列表先排除不同类别、不同基础单位及存在阻断项的原料，再按风险和单位成本排序。每克或每毫升成本按每包报价除以净含量计算。下表均基于初始示例中的 `MAT-001`。

| 候选 | 结果 | 处理 |
| --- | --- | --- |
| `MAT-004` | `OK` 规则检查通过 | 补齐证据后可申请，仍须采购和研发审批 |
| `MAT-002` | `REVIEW` 需人工复核 | 钠含量变化，需复核用量 |
| `MAT-003` | `BLOCK` 禁止申请 | 新增小麦过敏原 |
| `MAT-005` | `BLOCK` 禁止申请 | 缺少钠含量资料 |

### 权限与审批要求

账号须有所属部门。可为岗位配置 `supply_view`、`supply_edit`、`supply_apply`、`supply_purchase`、`supply_rd`、`supply_publish` 角色，或对应的 `supply:view` 等权限。后台管理员拥有全部操作权限，采购与研发仍须使用不同账号。采购、研发和发布人可查看本部门的申请，其他岗位仅能查看自己的申请。

有申请权限、双方均有当前绑定的有效引用且无阻断项时，分析接口会签发本人可用、30 分钟有效的一次性票据。提交、审核通过和发布时都会重新核对相关原料和配方、门店、风险以及已引用文档的版本。相关数据变化时需要重新分析。审核或驳回必须填写意见。

### 发布对配方的影响

发布时仅替换直接引用旧原料的配方，保持原用量和单位，将这些配方的版本加一。下游菜品仍显示在影响范围中。导入目录不能直接改写已有配方的用料。原料换品牌或供应商须新增编码，净含量、配料、过敏原或钠含量变化须更新规格版本。

## 接口与工具

供应链和后台 RAG 工作台使用管理端登录令牌，请求头为 `Authorization: Bearer <token>`。部门和操作人由后端从登录身份中获取。

| 入口 | 功能 |
| --- | --- |
| `GET /supply/workspace`、`PUT /supply/catalog` | 获取部门目录与权限，携带当前 `revision` 保存目录 |
| `GET /supply/candidates?sourceCode=MAT-001` | 获取无阻断项的候选 |
| `POST /supply/agent` | 只读规划、工具调用记录、依据及用量 |
| `GET / PUT / DELETE /supply/bindings` | 查看、确认、更改或解除个人规格书关联 |
| `POST /supply/ask`、`POST /supply/analyze` | 只读问答、两种原料的替代分析 |
| `POST /supply/changes`、`GET /supply/changes` | 凭票据申请，查询本轮可见的最近 100 条非草稿记录 |
| `POST /supply/changes/{id}/decision` | 传入 `expectedStatus`、`action` 和 `comment`，处理审核、驳回或发布 |
| `GET /supply/evaluation/demo`、`POST /supply/evaluation` | 固定基准、当前目录的标注评测 |
| `POST /supply/mcp` | 无会话 JSON-RPC 工具调用，返回 JSON |
| `/ragWorkbench/*` | 后台资料入库、查询、语料版本和检索评测 |

使用初始演示库中的 `qa_ops` 调用 `POST /supply/analyze`，请求体如下。只对比结构化目录时可省略两个文档编号。

```json
{
  "sourceCode": "MAT-001",
  "targetCode": "MAT-002",
  "sourceDocumentId": 1,
  "targetDocumentId": 2,
  "generate": false
}
```

读取 `data.analysis` 查看风险与影响路径，读取 `data.evidence` 查看原文和降级提示。申请时将 `data.ticket` 与备注 `comment` 提交给 `POST /supply/changes`。`generate=false` 只关闭生成草稿，是否调用嵌入和重排服务取决于检索配置。

### 食品安全辅助审查

原料替代分析页新增批次、食品类别、用途、检测报告与可选 Tavily MCP 官方资料检索。审查结果随申请保存，提交、采购、研发及发布逐级确认。详细配置、操作和当前能力边界见 [食品安全辅助审查](docs/supply-safety.md)。当前提供资料缺口提示、报告摘录和公开线索，尚未自动判定添加剂限量或检测合格。缺少密钥时明确显示未配置，不模拟外部结果。

### MCP 只读工具

`supplier_catalog` 查询供应商目录，`inventory` 查库存包数，`purchase_quote` 查每包报价，`impact` 查影响路径，`candidate_search` 筛选候选。工具仅访问当前部门快照，不能提交申请或审批。下面的请求适用于使用 `MCP-Protocol-Version: 2025-11-25` 的客户端，使用 `Content-Type: application/json` 和后台登录令牌。

```json
{
  "jsonrpc": "2.0",
  "id": 1,
  "method": "tools/call",
  "params": {"name": "inventory", "arguments": {"code": "MAT-002"}}
}
```

初始演示数据的 `result.structuredContent.data.stockPacks` 为 `1200`。

## 数据与原业务表

本地演示使用 [初始化脚本](sql/supply_qa_local.sql)。在已有完整项目上升级时，先备份并在独立副本验证 [Flyway 迁移](ruoyi-admin/src/main/resources/db/migration/V20261223_01__supply_review.sql)。初始迁移创建四张供应链表，[后续迁移](ruoyi-admin/src/main/resources/db/migration/V20261224_01__supply_spec_binding.sql) 新增个人规格书绑定表。已运行旧版演示库时，正常启动后端由 Flyway 增量建表即可，无需重灌。

| 表 | 保存的数据 |
| --- | --- |
| `sc_spec_binding` | 部门、目录轮次、账号、原料、供应商、规格版本及文档批次 |
| `sc_workspace` | 部门当前目录版本、演示状态和当前轮次起始版本 |
| `sc_catalog_version` | 每个版本的 `catalog_json`，含原料、半成品、菜品、门店、报价和库存 |
| `sc_substitution` | 分析报告快照、申请及当前审批阶段 |
| `sc_approval_record` | 审批人、操作、意见和时间 |

演示库已含若依基础表、`rag_document`、`rag_ingest_task` 和 `ai_model_config`。原料和配方可用 [只读查询脚本](sql/supply_qa_check.sql) 展开。初始审批记录已归档，所以第一次打开审批列表时为空。

**只用供应链功能无需恢复原社区数据。** 原运营仪表盘依赖 `ms_recipe`、`ms_feed`、`ms_content_report`、`ms_feedback`、`ai_chat_log` 和 `food_recognition`。原推荐模块每天凌晨 3 点执行的清理任务还会访问 `ms_recommendation_behavior`，仅使用演示库长期运行时该任务可能报缺表。需要旧业务时请连接完整业务库的独立副本，在前端 `.env.development.local` 设置 `VITE_APP_SUPPLY_DEMO=false` 后重启。生产构建默认使用旧仪表盘。

## 评测与代码导航

[查看 50 题实测记录、耗时和计分限制](docs/supply-agent-evaluation.md)。

**[AI 评测中心](docs/supply-evaluation-center.md)** 支持自定义问答题库、锁定留出测试集、错题回归、Excel 和 JSON 导入导出。新建题库时可直接上传 Word（.docx）或文本型 PDF，预览并勾选题目。可先保存待标注题，补齐答案后再评测。[下载 Word 模板](docs/膳链智审-题库模板.docx)。可用 AI 生成候选问题，再由人工审核并独立标注。选择规则和一个或多个配置的聊天模型对照执行，查看逐题诊断、工具调用、双侧证据、风险、耗时和 Tokens。题库和历史报告按部门与账号隔离。启动后由 Flyway 增量创建四张 sc_eval_ 表，无需重置业务目录。

**业务规则评测**提供 8 条固定样例，也可以上传 1 至 50 条独立标注，在当前目录评测菜品召回率、门店召回率、错误放行率、提示遗漏率和风险判断准确率。没有对应标注时，该指标返回 `null`。**RAG 工作台**另用 Hit@K、Recall@K、MRR@K、nDCG@K 等指标评估检索效果。两组指标都不能替代人工检查生成内容。

| 关注点 | 代码 |
| --- | --- |
| 规则、成本与路径 | [SupplyAnalyzer](ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyAnalyzer.java) · [示例目录](ruoyi-kitchen/src/main/resources/supply/demo.json) |
| 双方规格书与引用 | [SupplyEvidence](ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyEvidence.java) · [RagIndexService](ruoyi-kitchen/src/main/java/com/ruoyi/rag/RagIndexService.java) |
| 岗位、审批与版本 | [SupplyActor](ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyActor.java) · [SupplyService](ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyService.java) · [SupplyStore](ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyStore.java) |
| 只读查询与工具 | [SupplyAssistant](ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyAssistant.java) · [SupplyMcpController](ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyMcpController.java) |
| 评测与回归验证 | [SupplyEvaluation](ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyEvaluation.java) · [供应链测试](ruoyi-kitchen/src/test/java/com/ruoyi/supply) · [RAG 测试](ruoyi-kitchen/src/test/java/com/ruoyi/rag) |

在后端根目录运行 `mvn -pl ruoyi-admin -am test`。管理端运行 `npm run test:supply`、`npm run test:rag` 和 `npm run build:prod`。完整的文档入库、检索架构、模型参数、App 接口和 ES 集成测试见 [知识库与 AI 技术说明](docs/rag-reference.md)。

## 团队与许可

膳链智审基于 [若依](https://gitee.com/y_project/RuoYi-Vue) 开发。阮冬旭（Git 提交账号 `ruand`）主要参与原项目的模型接入、智能对话、食物识别与知识库问答，后续在 RAG 基础上扩展了供应链审查。社区、菜谱等业务由团队协作完成，具体贡献可查阅提交历史。保留原版权声明和 [许可证](LICENSE)。
