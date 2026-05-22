package io.agentscope.rag.simplefaq.config;

import io.agentscope.core.ReActAgent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class AgentStartupLogger implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AgentStartupLogger.class);

    private final AgentProperties agentProperties;
    private final ObjectProvider<ReActAgent> reActAgentProvider;

    public AgentStartupLogger(AgentProperties agentProperties, ObjectProvider<ReActAgent> reActAgentProvider) {
        this.agentProperties = agentProperties;
        this.reActAgentProvider = reActAgentProvider;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!agentProperties.isEnabled()) {
            log.warn("agentscope.agent.enabled=false, /api/v1/faq/chat is unavailable");
            return;
        }
        ReActAgent agent = reActAgentProvider.getIfAvailable();
        if (agent != null) {
            log.info("ReActAgent bean ready for FAQ chat (ragMode={})", agentProperties.getRagMode());
        } else {
            log.error(
                    "ReActAgent bean NOT created. Check agentscope.agent.dashscope-api-key and startup errors above.");
        }
    }
}
