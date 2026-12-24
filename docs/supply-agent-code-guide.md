# 膳链智审新增代码导读

从页面跟到 Java，再回到页面。第一次只读第 1 到 4 节，跑通一句“MAT-002 库存和报价是多少？”第二次再读双侧规格书和审批。每段代码都摘自当前工作区，省略了上下文，不能把片段单独复制运行。

## 0　先把工程打开对

- 后端在 ms_stu_pro396_server。用 IDEA 打开根 pom.xml，业务代码在 ruoyi-kitchen/src/main/java/com/ruoyi/supply，文档检索在同级 rag 包。启动模块在 ruoyi-admin。
- 前端在同级 ms_stu_pro396_admin。打开 src/views/supply 和 src/api/kitchen/supply.js。后端仓库内的 ruoyi-ui 没有这次页面。跨仓链接按两个仓库在本机同级目录编写。
- 在 IDEA 里双击 Shift 搜类名，Ctrl+G 输入行号，Ctrl+B 跟进方法，Alt+左箭头回退。行号随代码修改会移动，优先认方法名。F8 看下一行，F7 进方法，F9 放行到下一个断点。
- 浏览器打开开发者工具的网络面板，筛选 supply。切换两种模式，比较请求路径和响应 data。开发代理可能在路径前加 /dev-api。调试不要截图或分享登录令牌和文档全文。

### 哪些是这轮新增的？

| 范围 | 先读什么 | 负责什么 |
|---|---|---|
| 新增后端 | [SupplyAgent.java 第 44 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyAgent.java#L44)、[SupplyPlanner.java 第 37 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyPlanner.java#L37) | 执行循环与下一步动作选择 |
| 新增后端 | [SupplyBindings.java 第 42 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyBindings.java#L42)、[SupplyTools.java 第 18 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyTools.java#L18) | 个人绑定、与 MCP 复用的只读目录操作 |
| 新增数据表 | [V20261224_01__supply_spec_binding.sql 第 1 行](../ruoyi-admin/src/main/resources/db/migration/V20261224_01__supply_spec_binding.sql#L1) | 看 sc_spec_binding 的主键、唯一约束与文档批次 |
| 改造已有类 | [SupplyAssistant.java 第 38 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyAssistant.java#L38)、[SupplyController.java 第 22 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyController.java#L22)、[SupplyService.java 第 52 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyService.java#L52)、[SupplyEvidence.java 第 235 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyEvidence.java#L235)、[SupplyMcpController.java 第 81 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyMcpController.java#L81) | 解析、接口、票据条件、选句和工具复用 |
| 改造已有页面 | [assistant.vue 第 19 行](../../ms_stu_pro396_admin/src/views/supply/assistant.vue#L19)、[analysis.vue 第 48 行](../../ms_stu_pro396_admin/src/views/supply/analysis.vue#L48)、[evaluation.vue 第 9 行](../../ms_stu_pro396_admin/src/views/supply/evaluation.vue#L9)、[supply.js 第 19 行](../../ms_stu_pro396_admin/src/api/kitchen/supply.js#L19) | 模式切换、绑定、评测入口和请求封装 |
| 新增前端 | [AgentBenchmark.vue 第 66 行](../../ms_stu_pro396_admin/src/views/supply/components/AgentBenchmark.vue#L66)、[agentBenchmark.js 第 59 行](../../ms_stu_pro396_admin/src/views/supply/agentBenchmark.js#L59) | 发起对照评测、判分、统计 |
| 原有能力继续复用 | [SupplyAnalyzer.java 第 56 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyAnalyzer.java#L56)、[SupplyStore.java 第 50 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyStore.java#L50)、[RankFusion.java 第 8 行](../ruoyi-kitchen/src/main/java/com/ruoyi/rag/RankFusion.java#L8) | 规则计算、目录快照和检索融合 |

## 1　点击「供应链问答 → 查询」，请求去哪了？

打开 [assistant.vue 第 152 行](../../ms_stu_pro396_admin/src/views/supply/assistant.vue#L152) 的 ask，先找到 mode。再打开 [supply.js 第 5 行](../../ms_stu_pro396_admin/src/api/kitchen/supply.js#L5) 的 call，看它如何拼接 URL、如何把响应拆出 data。

取自 [assistant.vue 第 161 行](../../ms_stu_pro396_admin/src/views/supply/assistant.vue#L161)，读到第 166 行。

```javascript
if (mode.value === 'agent') {
  const data = await askAgent(submitted.value)
  if (data.revision !== workspace.value.revision) throw new Error('目录已更新，请先刷新目录再提问')
  run.value = data
  answer.value = data.answer
} else answer.value = await askSupply(submitted.value)
```

agent 模式把整个执行结果放进 run，把其中的 answer 用于显示。规则查询直接返回回答。页面还会核对 revision，避免把旧结果放在新目录上。

取自 [SupplyController.java 第 22 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyController.java#L22)，读到第 25 行。

```java
@PostMapping("/agent")
public AjaxResult agent(@RequestBody Question body) {
    return AjaxResult.success(agent.ask(current(), body.question()));
}
```

这里是 POST /supply/agent，参数只有 question。current() 从登录身份取得部门和权限。规则查询走另一个入口 POST /supply/ask，不会先调用 Agent。

先在 [SupplyActor.java 第 14 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyActor.java#L14) 看身份，再把断点放在 [SupplyAgent.java 第 44 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyAgent.java#L44) 的 ask。观察 snapshot.revision()、resolved.materials() 和 resolved.clarification()。这是一次返回结构化 JSON 的请求，与旧版聊天逐段 SSE 返回不同。

## 2　模型之前，Java 已经确定了什么？

取自 [SupplyAgent.java 第 46 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyAgent.java#L46)，读到第 50 行。

```java
var snapshot = store.load(user.deptId(), false);
var resolved = SupplyAssistant.resolve(snapshot.catalog(), question);
if (resolved.clarification() != null) return new Result("CLARIFY", snapshot.revision(), resolved.clarification(),
        List.of(), List.of(), List.of(), elapsed(start), 0, 0);
var run = new Run(user, snapshot, resolved, start);
```

load 的第二个参数是是否加写锁。此处读快照，不在推理期间占用审批的写锁。能明确判断有歧义时，直接返回 CLARIFY。

进入 [SupplyAssistant.java 第 38 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyAssistant.java#L38) 的 resolve。先找编码、品牌、名称，再判断是否替代。到第 54–65 行看 between 和 reverse。拿三句话分别观察 rows 的排列。

| 输入 | 应看到的结果 |
|---|---|
| 用 MAT-002 替代 MAT-001 | 原料 MAT-001，候选 MAT-002，compare 为真 |
| MAT-001 和 MAT-002 能替换吗 | 先问方向，不给模型猜 |
| MAT-002 库存和报价是多少 | 只有 MAT-002，goals 中应包含 inventory 和 purchase_quote |

[SupplyAssistant.java 第 26 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyAssistant.java#L26) 的 goals 记录问题明确要查的内容。它用来判断有没有漏答，实际顺序还要看下一步模型选择。

## 3　Agent 如何选择工具，又如何被约束？

打开 [SupplyAgent.java 第 97 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyAgent.java#L97)，先理解三个集合。allowed 是本轮允许执行的“动作＋参数”，required 记录必须完成的比较和两侧取证，goals 记录用户明确提出的查询目标。

取自 [SupplyAgent.java 第 96 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyAgent.java#L96)，读到第 99 行。

```java
if (resolved.compare()) {
    require(new Action("compare", source, rows.get(1).code()));
    for (var m : rows) require(new Action("specification", m, null));
}
```

例如 A 换 B 时会登记 compare A B、specification A 和 specification B。这里只登记要求，真正调用发生在 execute 中。

取自 [SupplyPlanner.java 第 37 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyPlanner.java#L37)，读到第 43 行。

```java
Choice next(String question, List<String> allowed, List<String> observations, int seconds) {
    var schema = Map.of("type", "object", "required", List.of("action"), "additionalProperties", false,
            "properties", Map.of("action", Map.of("type", "string", "enum", allowed)));
    var data = json.createObjectNode().put("用户问题", question);
    data.set("已执行及结果", json.valueToTree(observations));
    data.set("可选操作", json.valueToTree(allowed));
```

把候选动作做成 JSON Schema 枚举。模型得到问题、允许的动作和简短观察。工具的真实实现、授权和业务判断都在 Java 端。

取自 [SupplyAgent.java 第 136 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyAgent.java#L136)，读到第 140 行。

```java
var choice = planner.next(question, choices, observations, Math.max(1, timeout - (int)(elapsed(start)/1000)));
input += choice.inputTokens();
output += choice.outputTokens();
key = choice.action();
if (!choices.contains(key)) throw new IllegalStateException();
```

模型返回后再验证一次成员资格。key 包含工具名和已限定的参数。规划异常或动作无效时停止，页面可以改用规则查询。

取自 [SupplyAgent.java 第 164 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyAgent.java#L164)，读到第 167 行。

```java
for (String key : List.copyOf(required)) {
    goals.remove(allowed.get(key).name());
    call(key, "GUARD");
}
```

对照第 153 行的 MODEL。工具执行后会从 allowed 和 required 中移除，缺的必要项才由 GUARD 补做。FAILED 和 CLARIFY 不会强行补出一个结论。

调试时别长时间停在工作线程上。[SupplyAgent.java 第 58 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyAgent.java#L58) 默认等待 90 秒，池最多并行 4 个任务，每次最多 8 次工具调用。断点暂停也可能让外层超时，想看整个循环可用日志断点，仅打印动作名与状态。

## 4　库存和价格究竟从哪来？

取自 [SupplyAgent.java 第 257 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyAgent.java#L257)，读到第 263 行。

```java
case "inventory", "purchase_quote" -> {
    var data = (JsonNode) SupplyTools.query(json, a.name(), catalog, json.createObjectNode().put("code", code));
    boolean stock = a.name().equals("inventory");
    var value = data.path(stock ? "stockPacks" : "pricePerPack");
    if (!value.isNumber()) throw new IllegalArgumentException(stock ? "库存待核实" : "报价待核实");
    return code + (stock ? " 库存 " + value.asText() + " 包" : " 每包报价 " + value.asText() + " 元");
}
```

进入 SupplyTools.query，按编码从本次目录快照取 Material，再分别读 stockPacks 和 pricePerPack。模型负责选操作，报价金额来自目录。

在 [SupplyTools.java 第 31 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyTools.java#L31) 看两个字段。初始 [demo.json](../ruoyi-kitchen/src/main/resources/supply/demo.json#L1) 中 MAT-002 的库存为 1,200 包，报价为每包 16 元。运行时读取的是 MySQL 当前部门版本，示例文件仅用于初始化或固定示例，目录变化后数值以实际版本为准。

回到 [SupplyAgent.java 第 173 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyAgent.java#L173) 检查结束时的 revision。打开页面的“工具调用记录”，将 steps 中的 name、code、origin、ok、ms 对上 [assistant.vue 第 56 行](../../ms_stu_pro396_admin/src/views/supply/assistant.vue#L56)。两次操作先后可能变化，重点看两项需求是否都满足。

**易混点**　MCP 对外提供供应商、库存、报价、候选和影响 5 项。内部还有 compare 与 specification。内部 Agent 在同一个 Java 进程直接调用业务方法，不需要先发 HTTP 到 /supply/mcp。

## 5　检索前先绑定，如何防止拿错规格书？

页面选“原料替代分析 → 检索个人规格书”，打开 [analysis.vue 第 212 行](../../ms_stu_pro396_admin/src/views/supply/analysis.vue#L212) 的 saveBinding。选择本人已发布的文档后确认，先看发给 PUT /supply/bindings 的字段。

取自 [analysis.vue 第 215 行](../../ms_stu_pro396_admin/src/views/supply/analysis.vue#L215)，读到第 216 行。

```javascript
const { code, supplier, specVersion } = side.material
const data = { revision: workspace.value.revision, code, documentId: doc.id, indexVersion: doc.indexVersion }
```

前端发送目录版本、原料编码、文档编号和索引批次。登录用户和部门由服务端获取。

取自 [SupplyBindings.java 第 52 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyBindings.java#L52)，读到第 57 行。

```java
var doc = evidence.selected(input.documentId(), user.id());
if (doc == null || !doc.getIndexVersion().equals(input.indexVersion()))
    throw new IllegalArgumentException("规格书版本已变化，请刷新资料后确认");
String body = Objects.toString(doc.getContent(), "");
if (!contains(body, m.code()) || !contains(body, m.specVersion()))
    throw new IllegalArgumentException("规格书正文必须包含独立的原料编码 " + m.code() + " 和规格版本 " + m.specVersion());
```

后端检查当前用户能否读取该文档、批次有无变化，并要求正文中有独立编码和规格版本。看第 73 行 contains 的边界判断，MAT-0010 不能冒充 MAT-001。

继续读 [SupplyBindings.java 第 77 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyBindings.java#L77) 的 current。dept_id 管部门，start_revision 管当前目录轮次，owner_id 管个人，material_code 管原料。supplier 和 spec_version 要匹配。文档重建可能保持 documentId 不变，但 indexVersion 变化使旧绑定失效。

## 6　原有 RAG 怎么接到两份规格书？

**入库时**，从 [RagServiceImpl.java 第 61 行](../ruoyi-kitchen/src/main/java/com/ruoyi/service/impl/RagServiceImpl.java#L61) 跟到解析后的章节、切片、向量化、写 ES、条件发布。重建走 [RagServiceImpl.java 第 93 行](../ruoyi-kitchen/src/main/java/com/ruoyi/service/impl/RagServiceImpl.java#L93)，先构建新批次。异步入口另看 [RagIngestJobs.java 第 122 行](../ruoyi-kitchen/src/main/java/com/ruoyi/rag/RagIngestJobs.java#L122)。这几步不需要每问一次问题就重做。

**查询时有两个入口**。Agent 在 [SupplyAgent.java 第 213 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyAgent.java#L213) 调 bindings.lookup，针对当前原料读一份绑定，证据 side 标原料编码。正式分析走下面的 collect，同时处理两侧，side 是 SOURCE 或 TARGET。

取自 [SupplyEvidence.java 第 58 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyEvidence.java#L58)，读到第 62 行。

```java
append("SOURCE", "原料 A", a, analysis.source(), sources, warnings);
append("TARGET", "候选 B", b, analysis.target(), sources, warnings);
verify(sources, userId);
String summary = request.generate() ? draft(analysis, sources, warnings) : "";
return new EvidenceResult(List.copyOf(sources), summary, List.copyOf(warnings));
```

先分别取证再验证有效性。generate 只决定是否生成草稿。两边文档的读取权限在前面已经核对。

取自 [SupplyEvidence.java 第 145 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyEvidence.java#L145)，读到第 148 行。

```java
if (!lexical.isEmpty() || !vector.isEmpty()) {
    return RankFusion.rrf(List.of(lexical, vector), properties.getRrfConstant()).stream()
            .limit(properties.getCandidateK()).toList();
}
```

search 在指定用户、文档、版本范围内组合关键词和向量排名。先看第 166 行 valid，再看 RankFusion.rrf。没有有效命中时只回退到所选规格书内做文本匹配。

默认本地 qwen3.5 且无活动聊天配置时，[SupplyEvidence.java 第 235 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyEvidence.java#L235) 的 localDraft 让模型只选原句编号。下面这段用返回编号取回原句，再检查它是否属于对应一侧。

取自 [SupplyEvidence.java 第 274 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyEvidence.java#L274)，读到第 280 行。

```java
for (String side : sides) {
    var item = sentences.get(selected.path(side).textValue());
    if (item == null || refs.stream().noneMatch(r -> r.sourceId().equals(item.ref()) && side.equals(r.heading())))
        return "";
    out.append("\n").append("SOURCE".equals(side) ? "原料" : "候选").append("原文 [")
            .append(item.ref()).append("] ").append(item.text());
}
```

读第 225 行的引用编号校验，比较两层检查各自解决什么问题。选到的句子也可能与问题无关，最终仍需要人工核实。

## 7　为什么更便宜仍要复核？哪两份配方真正变了？

打开 [SupplyAnalyzer.java 第 56 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyAnalyzer.java#L56) 的 analyze，依次跟进 Graph、trace、compareMaterials、costChange 和 fingerprint。追踪从旧料出发，不从候选出发。

- [SupplyAnalyzer.java 第 154 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyAnalyzer.java#L154) 用入度检查环。[SupplyAnalyzer.java 第 187 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyAnalyzer.java#L187) 的 trace 记录不同路径，集合汇总后同一家店只记一次。
- 初始目录中，MAT-001 → 标准腌料 → 烤鸡腿排 → 烤鸡饭、鸡肉卷、鸡肉沙拉。另一支是 MAT-001 → 烧烤酱汁 → 烧烤鸡翅。
- A、B 都是 500 克一包。18 ÷ 500 和 16 ÷ 500 分别是 0.036、0.032 元/克，变化为 −11.11%。钠含量每 100 克从 2,800 升至 3,200 毫克，需复核。

取自 [SupplyAnalyzer.java 第 310 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyAnalyzer.java#L310)，读到第 315 行。

```java
Set<String> added = allergens(b.allergens());
added.removeAll(allergens(a.allergens()));
field("过敏原", a.allergens(), b.allergens(), added.isEmpty() ? REVIEW : BLOCK,
        added.isEmpty() ? "过敏原声明有变化，请人工复核" : "高风险，新增过敏原 " + String.join("、", added));
field("钠含量", a.sodium(), b.sodium(), REVIEW, "钠含量有变化，请研发复核用量");
field("每包报价", a.price(), b.price(), OK, null);
```

候选过敏原减去原料已有过敏原，剩下的是新增项。用 MAT-003 做反例，新增小麦触发 BLOCK。

## 8　为什么问答有结论，申请按钮却不可用？

取自 [SupplyService.java 第 58 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyService.java#L58)，读到第 65 行。

```java
EvidenceResult sources = evidence.collect(query, result, user.id());
boolean complete = sources.sources().stream().anyMatch(e -> "SOURCE".equals(e.side()))
        && sources.sources().stream().anyMatch(e -> "TARGET".equals(e.side()));
if (complete) bindings.verify(user.deptId(), user.id(), current.start(), result, sources.sources());
boolean apply = complete && user.permissions().contains("APPLY") && !"BLOCK".equals(result.risk());
var report = new Report(result, sources, apply ? UUID.randomUUID().toString() : null);
if (apply) store.draft(user, current.revision(), report);
return report;
```

正式分析入口 POST /supply/analyze 才可能生成 ticket。两侧证据完整、绑定仍有效、拥有 APPLY 且风险不为 BLOCK 才保存草稿。Agent 的 compare 不经过这段签发票据的逻辑。

1. [analysis.vue 第 267 行](../../ms_stu_pro396_admin/src/views/supply/analysis.vue#L267) 的 submit 只用 ticket 和备注提交。到 [SupplyService.java 第 74 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyService.java#L74) 看本部门、本人、本轮、DRAFT 和有效期校验。
2. [requests.vue 第 140 行](../../ms_stu_pro396_admin/src/views/supply/requests.vue#L140) 传入 expectedStatus、action 和 comment。到 [SupplyService.java 第 91 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyService.java#L91) 看 PURCHASE → RD → APPROVED → PUBLISHED，驳回进入 REJECTED。采购、研发不能同一人。
3. [SupplyService.java 第 125 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyService.java#L125) 的 verify 复算风险和相关依赖指纹，按申请人校验证据。[SupplyStore.java 第 50 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyStore.java#L50) 和 [SupplyStore.java 第 116 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyStore.java#L116) 分别看锁和带旧状态的条件更新。

取自 [SupplyCatalogs.java 第 90 行](../ruoyi-kitchen/src/main/java/com/ruoyi/supply/SupplyCatalogs.java#L90)，读到第 101 行。

```java
static Catalog replace(Catalog current, Analysis analysis) {
    Set<String> direct = Set.copyOf(analysis.impact().directRecipes());
    List<Recipe> recipes = current.recipes().stream().map(r -> {
        if (!direct.contains(r.code())) return r;
        var items = r.items().stream().map(i -> i.code().equals(analysis.source().code())
                ? new Item(analysis.target().code(), i.quantity(), i.unit()) : i).toList();
        return new Recipe(r.code(), r.name(), r.type(), Math.addExact(r.version(), 1), items, r.stores());
    }).toList();
    var result = new Catalog(current.materials(), recipes);
    SupplyAnalyzer.validate(result);
    return result;
}
```

只有直接使用旧料的 PREP-01 和 PREP-02 更改用料、保留数量和单位并增加版本。下游 4 道菜在影响范围内，无须全部改配方。发布会改变目录，练习可停在确认前。

## 9　50 道题是谁打分的？

[AgentBenchmark.vue 第 66 行](../../ms_stu_pro396_admin/src/views/supply/components/AgentBenchmark.vue#L66) 逐题调用 [agentBenchmark.js 第 78 行](../../ms_stu_pro396_admin/src/views/supply/agentBenchmark.js#L78)，同一问题分别跑规则和 Agent，再由 [agentBenchmark.js 第 59 行](../../ms_stu_pro396_admin/src/views/supply/agentBenchmark.js#L59) 的 grade 对照标注。这里和后端 /supply/evaluation 的业务评测、RagEvaluator 的片段评测是三个入口。

取自 [agentBenchmark.js 第 87 行](../../ms_stu_pro396_admin/src/views/supply/agentBenchmark.js#L87)，读到第 94 行。

```javascript
row.agent = grade(c, run.answer, run)
row.status = run.status
row.calls = run.steps.length
row.ok = run.steps.filter(s => s.ok).length
row.tokens = run.inputTokens + run.outputTokens
row.model = run.steps.filter(s => s.origin === 'MODEL').length
row.matched = run.steps.filter(s => s.origin === 'MODEL' && c.tools?.includes(s.name) &&
  s.code === c.code && (!c.target || s.target === c.target)).length
```

row.agent 是任务结果。row.ok 是成功步骤数。row.model 仅统计 MODEL。工具和参数符合标注才计入 matched。缺资料题按预期返回 PARTIAL 也可以通过。

[开发回归记录](supply-agent-evaluation.md)中，任务通过 50/50，工具成功 54/61，模型选择命中 44/49。12 次系统补查不进模型选择分母。固定题库针对初始目录与指定绑定，别为了复现实验去重置正在使用的业务目录。

## 10　不用先启动所有服务，也能从测试读懂边界

在 IDEA 打开对应测试，先看输入，再看断言。测试中的模拟对象与真实服务分开理解。

| 你想证明什么 | 从哪个测试开始 | 重点观察 |
|---|---|---|
| 歧义是否花费模型调用 | [SupplyAgentTest.java 第 57 行](../ruoyi-kitchen/src/test/java/com/ruoyi/supply/SupplyAgentTest.java#L57) | 规划器是否被执行 |
| 缺证据会不会抹掉阻断 | [SupplyAgentTest.java 第 64 行](../ruoyi-kitchen/src/test/java/com/ruoyi/supply/SupplyAgentTest.java#L64) | 比较方向、状态、证据 |
| 文档重建是否失效 | [SupplyBindingsTest.java 第 58 行](../ruoyi-kitchen/src/test/java/com/ruoyi/supply/SupplyBindingsTest.java#L58) | 编码边界、规格与批次 |
| 多路径是否重复统计 | [SupplyAnalyzerTest.java 第 43 行](../ruoyi-kitchen/src/test/java/com/ruoyi/supply/SupplyAnalyzerTest.java#L43) | 路径数与菜品数 |
| 本地模型草稿是否核验引用 | [SupplyEvidenceTest.java 第 141 行](../ruoyi-kitchen/src/test/java/com/ruoyi/supply/SupplyEvidenceTest.java#L141) | 选句与双侧校验 |
| 能否重复发布 | [SupplyServiceTest.java 第 119 行](../ruoyi-kitchen/src/test/java/com/ruoyi/supply/SupplyServiceTest.java#L119) | 单据状态与资料版本 |

**脱稿检查**　合上代码，说清楚为什么同一条请求里会有 MODEL 和 GUARD，为什么看到 REVIEW 却可能拿不到票据，为什么影响 4 道菜却只改 2 个配方。再打开上面的测试验证自己的答案。
