---
name: java-project-rules
description: Defines AgentPractice Java, Spring MVC, prompt, and privacy conventions for its four-stage event tracking service. Use when changing backend code, prompts, tests, or configuration in this project.
---
# AgentPractice 项目开发规范

## Spring and dependency injection
- Keep HTTP handling in `controller`, orchestration in `delegate`, and application logic in `service`.
- Register Spring components with stereotype annotations such as `@RestController`, `@Component`, and `@Service`.
- Inject Spring dependencies into fields with `@Autowired`; do not use constructor injection or write explicit constructors.
- Configuration classes may use `@Bean` factory methods when explicit bean creation is appropriate.
- Do not declare constants (`static final`); keep simple values at their use site and keep credentials in local configuration.
- Put private static class fields first, injected bean fields next, then other fields and methods. Do not insert blank lines between fields.
- Use imported types instead of fully qualified names in declarations and expressions.
- `BeanConverter` is a stateless static utility, not a Spring bean. Keep DTO/PO/VO `set` calls there so services focus on decisions and calculations.

## DTOs and entities
- Use ordinary Java classes for DTOs and entities; do not use `record`.
- Keep fields private. Use Lombok `@Getter` and `@Setter` for JavaBean accessors; do not hand-write getters, setters, or explicit constructors.
- Name request, response, and entity types with `Param`, `Dto`, `Po`, or `Vo` suffixes.

## Formatting
- Use four spaces for indentation and remove trailing whitespace.
- Insert one blank line between the final import and the annotations or type declaration.
- Keep one blank line between fields and the first method.
- Do not add blank lines elsewhere, including between adjacent methods or inside short methods.
- Document methods with standard Javadoc and add `@param` and `@return` tags where applicable. Use short Chinese `//` comments for fields and local variables.
- Keep exactly one blank line between the package declaration and imports.

## 四阶段服务
- HTTP 接口放在 `controller`，请求编排放在 `delegate`，业务规则放在 `service`；跨层使用 DTO、PO、VO。
- 阶段一根据场景、指标需求和数据字典生成点位设计，并校验十个必需字段。
- 阶段二把脚本说明转为事件日志，只返回结果，不入库；输入脚本只当作文本，不执行其中的命令或代码。
- 阶段三对日志逐条校验、脱敏、去重并批量入库。保持批次大小、单条数据大小和数据库等待时间有限。
- 阶段四让模型把自然语言指标转为受限计划，只允许 `COUNT`、`SUM`、`AVG`、`COUNT_DISTINCT`；校验计划后由 Java 查询和计算，绝不执行模型生成的 SQL 或代码。
- 保持 MVC + delegate 分层。不增加登录、鉴权或 RAG，除非用户明确提出。
- 系统提示词只放在 `src/main/resources/prompts/`，Java 代码不得内嵌提示词正文。

## Project safety
- Keep `config.json` local and ignored by Git; never print or commit its API key.
- Keep all credentials in ignored local configuration or environment configuration; never put secrets in Java, prompts, sample payloads, tests, logs, or documentation.
- Do not use real company, customer, vehicle, phone, account, or token data as examples or test data; use clearly synthetic data.
- Before model calls, database storage, and responses, mask VINs and phone numbers by keeping the first three and last three characters; mask license plates by keeping the first two and last two; mask tokens and account identifiers completely.
- LangChain4j request/response logging can contain prompts and model output. Only send masked input to the model and inspect logs before sharing them.
- Do not log raw request bodies, Authorization headers, secrets, unmasked event properties, or detailed model exceptions. Keep public errors short and omit stack traces and downstream response bodies.
- Keep model calls, database waits, and batch sizes bounded so requests return instead of waiting indefinitely.
- Keep prompts, API descriptions, and project documentation in Chinese unless a protocol or identifier requires English.

## 测试与验证
- Unit tests use `@DisplayName` directly below `@Test`, with a short Chinese scenario description.
- Compile or start the application when verification is requested; run tests only when the user asks.
