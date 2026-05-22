package io.agentscope.rag.simplefaq.config;

import io.agentscope.core.ReActAgent;
import io.agentscope.core.memory.InMemoryMemory;
import io.agentscope.core.model.DashScopeChatModel;
import io.agentscope.core.rag.Knowledge;
import io.agentscope.core.rag.RAGMode;
import io.agentscope.core.rag.model.RetrieveConfig;
import io.agentscope.core.tool.Toolkit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.DependsOn;

@Configuration
@ConditionalOnProperty(prefix = "agentscope.agent", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ReActAgentConfiguration {

    private static final Logger log = LoggerFactory.getLogger(ReActAgentConfiguration.class);

    @Bean
    public Toolkit faqAgentToolkit() {
        return new Toolkit();
    }

    /**
     * 勿在配置类上使用 {@code @ConditionalOnBean(Knowledge.class)}：
     * 配置类加载顺序早于 faqKnowledge 注册时会导致本配置整类被跳过，ReActAgent 永不创建。
     */
    @Bean
    @DependsOn("faqKnowledge")
    public ReActAgent faqAssistantAgent(
            AgentProperties agentProperties,
            @Qualifier("faqKnowledge") Knowledge faqKnowledge,
            Toolkit faqAgentToolkit) {

        String apiKey = agentProperties.getDashscopeApiKey();
        if (apiKey == null || apiKey.isBlank()) {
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

        ReActAgent agent =
                ReActAgent.builder()
                        .name("FaqAssistant")
                        .sysPrompt(agentProperties.getSystemPrompt())
                        .model(
                                DashScopeChatModel.builder()
                                        .apiKey(apiKey)
                                        .modelName(agentProperties.getModelName())
                                        .build())
                        .toolkit(faqAgentToolkit)
                        .memory(new InMemoryMemory())
                        .knowledge(faqKnowledge)
                        .ragMode(ragMode)
                        .retrieveConfig(retrieveConfig)
                        .build();

        log.info("ReActAgent created: ragMode={}, model={}", ragMode, agentProperties.getModelName());
        return agent;
    }
}
