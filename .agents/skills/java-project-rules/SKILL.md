---
name: java-project-rules
description: Defines AgentPractice conventions for Java, Spring injection, MVC layering, DTOs, formatting, and secrets. Use when creating or changing Java code, Spring components, DTOs, or Maven configuration in this project.
---
# AgentPractice Java Rules

## Spring and dependency injection
- Keep HTTP handling in `controller`, orchestration in `delegate`, and application logic in `service`.
- Register Spring components with stereotype annotations such as `@RestController`, `@Component`, and `@Service`.
- Inject Spring dependencies into fields with `@Autowired`; do not use constructor injection or write explicit constructors.
- Configuration classes may use `@Bean` factory methods when explicit bean creation is appropriate.
- Do not declare constants (`static final`); keep simple values at their use site and keep credentials in local configuration.

## DTOs and entities
- Use ordinary Java classes for DTOs and entities; do not use `record`.
- Keep fields private. Use Lombok `@Getter` and `@Setter` for JavaBean accessors; do not hand-write getters, setters, or explicit constructors.

## Formatting
- Use four spaces for indentation and remove trailing whitespace.
- Insert one blank line between the final import and the annotations or type declaration.
- Keep one blank line between fields and the first method.
- Do not add blank lines elsewhere, including between adjacent methods or inside short methods.

## Project safety
- Keep `config.json` local and ignored by Git; never print or commit its API key.
- Enable LangChain4j request/response logging only for local learning; prompt and tool data may appear in logs.
- Do not add authentication, persistence, or unrelated features unless requested.
- Compile or start the application when verification is requested; run tests only when the user asks.