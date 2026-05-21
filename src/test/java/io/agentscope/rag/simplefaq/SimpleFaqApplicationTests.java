package io.agentscope.rag.simplefaq;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@TestPropertySource(
        properties = {
            "agentscope.rag.simple.embedding.api-key=sk-test-key",
            "agentscope.rag.simple.faq.bootstrap-on-startup=false",
            "agentscope.agent.enabled=false",
            "agentscope.agent.dashscope-api-key=sk-test"
        })
class SimpleFaqApplicationTests {

    @Test
    void contextLoads() {}
}
