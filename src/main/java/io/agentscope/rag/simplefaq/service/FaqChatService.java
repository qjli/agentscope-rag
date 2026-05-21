package io.agentscope.rag.simplefaq.service;

import io.agentscope.core.ReActAgent;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.core.message.TextBlock;
import io.agentscope.rag.simplefaq.faq.FaqIndexRegistry;
import io.agentscope.rag.simplefaq.web.dto.ChatRequest;
import io.agentscope.rag.simplefaq.web.dto.ChatResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnBean(ReActAgent.class)
public class FaqChatService {

    private final ReActAgent faqAssistantAgent;
    private final FaqIndexRegistry registry;

    public FaqChatService(ReActAgent faqAssistantAgent, FaqIndexRegistry registry) {
        this.faqAssistantAgent = faqAssistantAgent;
        this.registry = registry;
    }

    public ChatResponse chat(ChatRequest request) {
        if (!registry.isReady()) {
            throw new IllegalStateException(
                    "FAQ knowledge base is not ready. Configure DASHSCOPE_API_KEY and reload FAQ index.");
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
