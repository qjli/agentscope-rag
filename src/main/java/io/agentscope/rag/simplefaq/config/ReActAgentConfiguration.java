package io.agentscope.rag.simplefaq.config;

import io.agentscope.core.ReActAgent;
import io.agentscope.core.memory.InMemoryMemory;
import io.agentscope.core.model.DashScopeChatModel;
import io.agentscope.core.rag.Knowledge;
import io.agentscope.core.rag.RAGMode;
import io.agentscope.core.rag.model.RetrieveConfig;
import io.agentscope.core.tool.Toolkit;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(prefix = "agentscope.agent", name = "enabled", havingValue = "true", matchIfMissing = true)
@ConditionalOnBean(Knowledge.class)
public class ReActAgentConfiguration {

    @Bean
    public Toolkit faqAgentToolkit() {
        return new Toolkit();
    }

    @Bean
    public ReActAgent faqAssistantAgent(
            AgentProperties agentProperties, Knowledge faqKnowledge, Toolkit faqAgentToolkit) {

        if (agentProperties.getDashscopeApiKey() == null
                || agentProperties.getDashscopeApiKey().isBlank()) {
            throw new IllegalStateException(
                    "agentscope.agent.dashscope-api-key is required when agentscope.agent.enabled=true");
        }

        AgentProperties.RetrieveProperties retrieve = agentProperties.getRetrieve();
        RetrieveConfig retrieveConfig =
                RetrieveConfig.builder()
                        .limit(retrieve.getLimit())
                        .scoreThreshold(retrieve.getScoreThreshold())
                        .build();

        RAGMode ragMode = agentProperties.getRagMode() != null ? agentProperties.getRagMode() : RAGMode.GENERIC;

        return ReActAgent.builder()
                .name("FaqAssistant")
                .sysPrompt(agentProperties.getSystemPrompt())
                .model(
                        DashScopeChatModel.builder()
                                .apiKey(agentProperties.getDashscopeApiKey())
                                .modelName(agentProperties.getModelName())
                                .build())
                .toolkit(faqAgentToolkit)
                .memory(new InMemoryMemory())
                .knowledge(faqKnowledge)
                .ragMode(ragMode)
                .retrieveConfig(retrieveConfig)
                .build();
    }
}
