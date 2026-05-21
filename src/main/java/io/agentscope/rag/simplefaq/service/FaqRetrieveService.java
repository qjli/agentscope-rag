package io.agentscope.rag.simplefaq.service;

import io.agentscope.core.rag.Knowledge;
import io.agentscope.core.rag.model.Document;
import io.agentscope.core.rag.model.RetrieveConfig;
import io.agentscope.rag.simplefaq.faq.FaqIndexRegistry;
import io.agentscope.rag.simplefaq.web.dto.DocumentDto;
import io.agentscope.rag.simplefaq.web.dto.RetrieveRequest;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class FaqRetrieveService {

    private final Knowledge faqKnowledge;
    private final RetrieveConfig defaultRetrieveConfig;
    private final FaqIndexRegistry registry;

    public FaqRetrieveService(
            Knowledge faqKnowledge, RetrieveConfig faqDefaultRetrieveConfig, FaqIndexRegistry registry) {
        this.faqKnowledge = faqKnowledge;
        this.defaultRetrieveConfig = faqDefaultRetrieveConfig;
        this.registry = registry;
    }

    public List<DocumentDto> retrieve(RetrieveRequest request) {
        if (!registry.isReady()) {
            throw new IllegalStateException(
                    "FAQ knowledge base is not ready. Configure DASHSCOPE_API_KEY and reload FAQ index.");
        }

        RetrieveConfig config =
                defaultRetrieveConfig
                        .mutate()
                        .limit(
                                request.getLimit() != null
                                        ? request.getLimit()
                                        : defaultRetrieveConfig.getLimit())
                        .scoreThreshold(
                                request.getScoreThreshold() != null
                                        ? request.getScoreThreshold()
                                        : defaultRetrieveConfig.getScoreThreshold())
                        .build();

        List<Document> documents =
                faqKnowledge.retrieve(request.getQuery().trim(), config).blockOptional().orElse(List.of());

        return documents.stream().map(DocumentDto::from).toList();
    }
}
