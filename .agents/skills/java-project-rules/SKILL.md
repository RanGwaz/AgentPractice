---
name: java-project-rules
description: Defines AgentPractice conventions for Java, Spring injection, MVC layering, DTOs, formatting, and secrets. Use when creating or changing Java code, Spring components, DTOs, or Maven configuration in this project.
---
# AgentPractice Java Rules

## Spring and dependency injection
- Keep HTTP handling in `controller`, orchestration in `delegate`, and application logic in `service`.
- Register Spring components with stereotype annotations such as `@RestController`, `@Component`, and `@Service`.
- Inject Spring dependencies into fields with `@Autowired`; do not use constructor injection or write explicit constructors.
- Do not add `@Bean` factory methods.
- Do not declare constants (`static final`); keep simple values at their use site and keep credentials in local configuration.

## DTOs and entities
- Use ordinary Java classes for DTOs and entities; do not use `record`.
- Keep fields private and provide getters and setters. Use the implicit no-argument constructor; do not add explicit constructors.

## Formatting
- Use four spaces for indentation and remove trailing whitespace.
- Avoid blank lines between imports, annotations, declarations, and methods.
- Keep one blank line between fields and the first method when it improves readability.
- Do not add empty lines within short methods or between adjacent methods.

## Project safety
- Keep `config.json` local and ignored by Git; never print or commit its API key.
- Do not add authentication, persistence, or unrelated features unless requested.
- Compile or start the application when verification is requested; run tests only when the user asks.