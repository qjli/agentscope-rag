package io.agentscope.rag.simplefaq.service;

import io.agentscope.core.ReActAgent;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.core.message.TextBlock;
import io.agentscope.rag.simplefaq.config.AgentProperties;
import io.agentscope.rag.simplefaq.faq.FaqIndexRegistry;
import io.agentscope.rag.simplefaq.web.dto.ChatRequest;
import io.agentscope.rag.simplefaq.web.dto.ChatResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

@Service
public class FaqChatService {

    private final ReActAgent faqAssistantAgent;
    private final FaqIndexRegistry registry;
    private final AgentProperties agentProperties;

    public FaqChatService(
            @Autowired(required = false) @Qualifier("faqAssistantAgent") ReActAgent faqAssistantAgent,
            FaqIndexRegistry registry,
            AgentProperties agentProperties) {
        this.faqAssistantAgent = faqAssistantAgent;
        this.registry = registry;
        this.agentProperties = agentProperties;
    }

    public ChatResponse chat(ChatRequest request) {
        if (!agentProperties.isEnabled()) {
            throw new IllegalStateException(
                    "Agent chat is disabled. Set agentscope.agent.enabled=true and configure"
                            + " agentscope.agent.dashscope-api-key.");
        }

        if (faqAssistantAgent == null) {
            throw new IllegalStateException(
                    "ReActAgent is not available. Check agentscope.agent.dashscope-api-key and"
                            + " restart the application. See startup log: ReActAgent bean ready");
        }

        if (!registry.isReady()) {
            throw new IllegalStateException(
                    "FAQ knowledge base is not ready. Configure DASHSCOPE_API_KEY and POST"
                            + " /api/v1/faq/reload.");
        }

        Msg userMsg =
                Msg.builder()
                        .role(MsgRole.USER)
                        .content(TextBlock.builder().text(request.getMessage().trim()).build())
                        .build();

        Msg reply = faqAssistantAgent.call(userMsg).block();
        String text = reply != null ? reply.getTextContent() : "";
        return new ChatResponse(text, request.getSessionId());
    }
}
