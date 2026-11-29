# AgentPractice
Just Learning Agent

JDK 20 + Spring Boot + LangChain4j 学习项目。DeepSeek API Key 从项目根目录的 `config.json`（字段 `DeepSeekApiKey`）读取；该文件已加入 `.gitignore`。

## 后端启动

```bash
mvn spring-boot:run
```

默认监听 `http://localhost:8080`。

## React 前端启动

另开一个终端：

```bash
cd frontend
npm install
npm run dev
```

打开 Vite 输出的本地地址（默认 `http://localhost:5173`）。开发服务器会把 `/api` 请求转发到 Spring Boot。

## Tools 调用示例

前端请求 `POST /api/v1/tools/chat`，也可以直接调用：

```json
{"message":"请调用加法工具计算 23 + 19，并告诉我结果。"}
```

调用链：Controller → Delegate → Service → LangChain4j AI Service → `CalculatorTools.add` → DeepSeek。

本地学习模式会记录 LangChain4j 的模型请求和响应；提示词与工具数据可能进入日志。