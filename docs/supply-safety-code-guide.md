# 膳链智审安全审查新增代码阅读指南

本次先沿用户操作阅读，再看协议和测试。IDEA 用双击 Shift 搜类名，Ctrl+B 跟进方法，Alt+左箭头返回。方法名比固定行号稳定。

## 1 从前端输入进入

打开同级管理端 src/views/supply/analysis.vue，搜索 safetyInput、SafetyInputs 和 runAnalysis。SafetyInputs.vue 展示批次、报告、食品类别和用途，调用 loadSafetyConfig 读取开关是否配置，未配置时禁用外部勾选。analysis.vue 将结构化 safety 参数交给 analyze。

依次定位 src/views/supply/components/SafetyInputs.vue、src/api/kitchen/supply.js、后端 SupplyController.analyze，再看 SupplyTypes.AnalyzeRequest。前端管理端位于 ms_stu_pro396_admin，后端内的旧 ruoyi-ui 没有本轮页面。

## 2 跟踪分析及核查

后端路径统一位于 ruoyi-kitchen/src/main/java/com/ruoyi/supply。SupplyService.analyze 先加载部门快照、执行 SupplyAnalyzer.analyze、验证双方绑定，再调用 SupplyEvidence.collect 和 SupplySafety.review，最后把 Review 放入 Report 并按原条件生成票据。

在 SupplySafety.java 先认 Options、Finding、Lab、Review 四个 record。review 检查配料声明、批次、两侧规格书、所选检测报告和过敏原变化。检测报告通过 evidence.selected 复用本人已发布文档校验。token 检查编号边界，excerpt 提供有限长度摘录，没有自动抽取检测值和合规结论。

建议在 review 中 Options 归一化后、读取报告后、外部调用返回后三处打断点。观察每条 Finding 为什么出现，避免只看最后 NEEDS_REVIEW。

## 3 阅读外部 MCP 客户端

打开 TavilyMcp.java，按 configured、search、Session.call、Session.send、searchResults、official 顺序读。

- configured 只检查开关和密钥是否非空，不检查密钥有效性及真实可达性。
- search 设置总预算，初始化并通知后发现工具，对双方各调用一次 tavily_search。
- Session 保存协议版本和会话头，call 检查 JSON-RPC 和请求编号。
- send 发送 HTTP，请求 Accept 声明两种响应格式。它目前收集整个响应字符串，再解析 JSON 或 SSE 事件块。
- searchResults 优先接受 structuredContent.results，否则解析 text 内容中的结构化 JSON。不能解析时返回未完成。
- official 解析 URI 并检查 HTTPS、host、userInfo 和端口，再按完整域名或带点后缀接受官方子域。

当前仅对搜索结果链接做展示过滤，后端没有自动抓取返回链接。部署配置中的 MCP 地址需要保持可信。真实密钥不写入日志或配置示例，故障响应不包含带密钥的上游 URL。

## 4 查看快照和审批

SupplyTypes.Report 新增 safety；SupplyStore.draft 把整个 Report 保存到原 report_json；SupplyStore.views 构造去除 ticket 的响应时保留 safety。没有新增安全表，旧 JSON 缺字段兼容为 null。

依次在 SupplyService.apply、acknowledge、decide、verify、auditNote 下断点。新快照提交、采购通过、研发通过和发布要求 safetyAcknowledged。verify 复核业务指纹、绑定、规格书和所选检测报告版本。驳回无需安全确认。历史无 safety 快照保持旧流程。

布尔确认不是检测结论，不能证明人员实际核验。当前资料缺口仍是人工待办，未实现关键缺项政策硬阻断。业务规则原有 BLOCK 持续有效。

## 5 回到展示组件

SafetyReport.vue 同时在分析和审批详情中使用。核对状态中文、报告摘录、批次提示、来源、发布日期和获取时间。AnalysisReport.vue 组合 SafetyReport；requests.vue 在确认后把 safetyAcknowledged 交给 decideChange。analysis.vue 的导出包含 safety。

安全审查输入变化会清除当前报告，更换原料会清除对应批次及检测报告，避免误把旧输入带入另一款原料。

## 6 测试应看哪些断言

- SupplySafetyTest 验证缺资料保持待复核、查询不含内部正文或用途、报告版本改变使复验失败、跨账号报告不可访问、批次边界和旧 JSON 兼容。
- TavilyMcpTest 用本地 HTTP 服务模拟初始化、通知、工具列表与调用，覆盖 JSON/SSE、伪装来源、配置关闭和 401。它不等于真实 Tavily 联调。
- SupplyServiceTest 的 safetyAcknowledgementIsRequiredOnServerAndPreservedInSnapshotAndAudit 验证服务端逐级确认、去票据时保留快照及审计备注。

后端指定测试命令如下。

```powershell
mvn -pl ruoyi-kitchen -am '-Dtest=Supply*Test,TavilyMcpTest' '-Dsurefire.failIfNoSpecifiedTests=false' test
```

前端验证使用 npm run test:supply、npm run test:rag、npm run build:prod。既有测试通过和编译成功不等于新增页面浏览器验收完成。

## 7 配置与实际接口

application.yml 中 supply.safety 读取 SUPPLY_SAFETY_ENABLED、SUPPLY_SAFETY_TAVILY_API_KEY 和 SUPPLY_SAFETY_MCP_URL，示例在 supply-local.properties.example。真实配置只写本地文件或受控环境变量。

在开发者工具网络面板查看 GET /supply/safety/config 和 POST /supply/analyze 的请求与返回。不要复制或分享 Authorization。先验证 NOT_REQUESTED 和 UNCONFIGURED，再在有真实密钥时检查成功、无结果、额度不足及超时。

## 8 与原代码的关系

原 SupplyMcpController 是对外提供内部业务工具的服务端；新 TavilyMcp 是调用外部搜索的客户端。内部 SupplyAgent 和 SupplyPlanner 本次没有增加自动联网动作，仍直接调用内部业务工具。安全搜索由分析服务按用户勾选触发。

目前未实现外部搜索独立并发限流、熔断、缓存、增量响应大小上限或发布前自动重查。食品标准限量库、自动剂量计算、报告真伪验证、扫描件 OCR 和公告精确批次匹配仍属于后续工作。
