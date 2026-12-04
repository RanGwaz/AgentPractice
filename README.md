# 埋点日志智能生成与处理服务

基于 Java 20、Spring Boot、LangChain4j 和 DeepSeek 的本地学习项目，演示从埋点设计到日志指标计算的四阶段流程。项目不包含登录鉴权和 RAG。

## 启动

在项目根目录 `config.json` 中配置 `DeepSeekApiKey`。该文件已加入 `.gitignore`，不要提交或分享其内容。

启动后端：

```bash
mvn spring-boot:run
```

另开终端启动前端：

```bash
cd frontend
npm install
npm run dev
```

打开 Vite 输出的地址，默认是 `http://localhost:5173`。前端通过开发代理将 `/api` 请求转到 Spring Boot 的 `8080` 端口。

## 运行四阶段流程 UT

在项目根目录执行：

```bash
mvn -Dtest=EventPipelineFlowTest test
```

该测试用 Mockito 模拟模型响应、用内存 H2 保存日志，不调用 DeepSeek，也不需要读取 `config.json`。它会验证两条日志入库、同批重复项去重，并得到 `COUNT=2`、`SUM=20`、`AVG=10`。

## 四阶段流程

1. `POST /api/v1/tracking/design/stream`：输入场景描述、指标需求和可选数据字典。服务以 SSE 转发 LangChain4j 模型片段，完成后把至少十个结构化字段定义登记到 `event_schemas`，供阶段三动态校验。同步接口 `POST /api/v1/tracking/design` 仍可供非流式调用。
2. `POST /api/v1/tracking/translate`：输入脚本和阶段一设计。模型将脚本描述转成日志样例，仅返回结果，不入库。
3. `POST /api/v1/tracking/logs/ingest`：批量提交日志。服务按阶段一 Schema 校验、脱敏、按 `logId` 唯一键去重，再使用 JDBC batch 写入 H2。旧路径 `/api/v1/tracking/logs` 继续可用。
4. `POST /api/v1/tracking/metrics/calculate`：输入自然语言指标需求、事件编码和本轮有效 `logIds`。模型只负责生成受限计算计划；Java 根据入库日志执行计数、求和、平均值或去重计数。旧路径 `/api/v1/tracking/metrics` 继续可用。

当前实现是由页面逐步推进的固定工作流，不是自主选择工具并循环执行的 Agent。模型负责整理设计、日志和指标计划；校验、脱敏、存储和计算由 Java 完成。任务等待上限为 600 秒，模型客户端在 570 秒超时；业务文本不做字符长度截断。

请求/响应 JSON、动态字段 Schema、重复处理与指标计算规则见 [埋点服务接口与流程](docs/埋点服务接口与流程.md)。

## 本地数据与安全

- H2 文件数据库放在项目根目录的 `data/`，已加入 `.gitignore`。
- 模型调用超时为 570 秒，整个任务等待上限为 600 秒；批量入库最多接收 1000 条，每条事件属性最多 16 KB。
- 阶段二的日志预览会显示脚本提供的明文业务值；确认入库时由服务端按字段名脱敏，账号标识和令牌完全遮蔽。
- LangChain4j 原始请求/响应日志已关闭。应用只记录提示词文件名以及请求、响应长度，不输出内容。
- 设计和转译请求会发送到当前配置的 DeepSeek 模型；接入公司数据前，应确认模型服务的数据使用和传输要求。
- Spring MVC、delegate、service 分层；各 Bean 通过字段注解注入。项目级约束见 [.agents/skills/java-project-rules/SKILL.md](.agents/skills/java-project-rules/SKILL.md)。
