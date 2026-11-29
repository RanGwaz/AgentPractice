package org.example.agentpractice.tools;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

@Component
public class CalculatorTools {
    @Tool("Add two integers and return their sum.")
    public int add(@P("The first integer") int left, @P("The second integer") int right) {
        return left + right;
    }
}
