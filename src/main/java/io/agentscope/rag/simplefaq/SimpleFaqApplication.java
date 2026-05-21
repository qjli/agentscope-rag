package io.agentscope.rag.simplefaq;

import io.agentscope.rag.simplefaq.config.AgentProperties;
import io.agentscope.rag.simplefaq.config.SimpleRagProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({SimpleRagProperties.class, AgentProperties.class})
public class SimpleFaqApplication {

    public static void main(String[] args) {
        SpringApplication.run(SimpleFaqApplication.class, args);
    }
}
