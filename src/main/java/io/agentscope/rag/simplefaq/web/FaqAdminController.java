package io.agentscope.rag.simplefaq.web;

import io.agentscope.rag.simplefaq.service.FaqAdminService;
import io.agentscope.rag.simplefaq.web.dto.FaqIndexStatusResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/faq")
@Tag(name = "FAQ Admin", description = "FAQ 索引状态与热加载")
public class FaqAdminController {

    private final FaqAdminService faqAdminService;

    public FaqAdminController(FaqAdminService faqAdminService) {
        this.faqAdminService = faqAdminService;
    }

    @GetMapping(value = "/status", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "FAQ 索引状态")
    public FaqIndexStatusResponse status() {
        return faqAdminService.status();
    }

    @PostMapping(value = "/reload", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "重新加载 FAQ", description = "清空 InMemoryStore 后从 classpath JSON 重建索引")
    public FaqIndexStatusResponse reload() {
        return faqAdminService.reload();
    }
}
