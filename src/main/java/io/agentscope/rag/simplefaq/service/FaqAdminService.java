package io.agentscope.rag.simplefaq.service;

import io.agentscope.rag.simplefaq.config.SimpleRagProperties;
import io.agentscope.rag.simplefaq.faq.FaqIndexRegistry;
import io.agentscope.rag.simplefaq.faq.FaqKnowledgeLoader;
import io.agentscope.rag.simplefaq.web.dto.FaqIndexStatusResponse;
import org.springframework.stereotype.Service;

@Service
public class FaqAdminService {

    private final FaqKnowledgeLoader loader;
    private final FaqIndexRegistry registry;
    private final SimpleRagProperties properties;

    public FaqAdminService(
            FaqKnowledgeLoader loader, FaqIndexRegistry registry, SimpleRagProperties properties) {
        this.loader = loader;
        this.registry = registry;
        this.properties = properties;
    }

    public FaqIndexStatusResponse status() {
        return new FaqIndexStatusResponse(
                registry.isReady(),
                registry.getFaqItemCount(),
                registry.getChunkCount(),
                registry.getLastLoadedAt(),
                registry.getLastError(),
                properties.getFaq().getDataLocation());
    }

    public FaqIndexStatusResponse reload() {
        if (!properties.getFaq().isReloadEnabled()) {
            throw new IllegalStateException("FAQ reload is disabled by configuration");
        }
        FaqKnowledgeLoader.LoadResult result = loader.reload();
        return new FaqIndexStatusResponse(
                registry.isReady(),
                result.itemCount(),
                result.chunkCount(),
                registry.getLastLoadedAt(),
                registry.getLastError(),
                result.location());
    }
}
