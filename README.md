# AgentPractice
Just Learning Agent

JDK 20 + Spring Boot + LangChain4j 学习项目。DeepSeek API Key 从项目根目录的 `config.json`（字段 `DeepSeekApiKey`）读取；该文件已加入 `.gitignore`。

## Tools 调用示例

启动：

```bash
mvn spring-boot:run
```

请求 `POST http://localhost:8080/api/v1/tools/chat`：

```json
{"message":"请调用加法工具计算 23 + 19，并说明结果。"}
```

调用链：Controller → Delegate → Service → LangChain4j AI Service → `CalculatorTools.add` → DeepSeek。