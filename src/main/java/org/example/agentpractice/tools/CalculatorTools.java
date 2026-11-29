package org.example.agentpractice.tools;

import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class CalculatorTools {

    private static final Logger log = LoggerFactory.getLogger(CalculatorTools.class);

    @Tool("Add two integers and return their sum.")
    public int add(@P("The first integer") int left, @P("The second integer") int right) {
        int result = left + right;
        log.info("CalculatorTools.add invoked: {} + {} = {}", left, right, result);
        return result;
    }
}