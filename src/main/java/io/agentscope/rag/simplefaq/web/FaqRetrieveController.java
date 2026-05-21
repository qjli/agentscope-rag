package io.agentscope.rag.simplefaq.web;

import io.agentscope.rag.simplefaq.service.FaqRetrieveService;
import io.agentscope.rag.simplefaq.web.dto.DocumentDto;
import io.agentscope.rag.simplefaq.web.dto.RetrieveRequest;
import io.agentscope.rag.simplefaq.web.dto.RetrieveResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/faq")
@Tag(name = "FAQ Retrieve", description = "SimpleKnowledge + InMemoryStore FAQ 检索")
public class FaqRetrieveController {

    private final FaqRetrieveService faqRetrieveService;

    public FaqRetrieveController(FaqRetrieveService faqRetrieveService) {
        this.faqRetrieveService = faqRetrieveService;
    }

    @PostMapping(value = "/retrieve", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "FAQ 向量检索", description = "基于 SimpleKnowledge 检索 FAQ 片段")
    public RetrieveResponse retrieve(@Valid @RequestBody RetrieveRequest request) {
        List<DocumentDto> documents = faqRetrieveService.retrieve(request);
        return new RetrieveResponse(request.getQuery(), documents);
    }
}
