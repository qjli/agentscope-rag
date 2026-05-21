package io.agentscope.rag.simplefaq.web;

import io.agentscope.rag.simplefaq.service.FaqChatService;
import io.agentscope.rag.simplefaq.web.dto.ChatRequest;
import io.agentscope.rag.simplefaq.web.dto.ChatResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/faq")
@ConditionalOnBean(FaqChatService.class)
@Tag(name = "FAQ Chat", description = "ReActAgent + SimpleKnowledge FAQ 对话")
public class FaqChatController {

    private final FaqChatService faqChatService;

    public FaqChatController(FaqChatService faqChatService) {
        this.faqChatService = faqChatService;
    }

    @PostMapping(value = "/chat", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "FAQ RAG 对话")
    public ChatResponse chat(@Valid @RequestBody ChatRequest request) {
        return faqChatService.chat(request);
    }
}
