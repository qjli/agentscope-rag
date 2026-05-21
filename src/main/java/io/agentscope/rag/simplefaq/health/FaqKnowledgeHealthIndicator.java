package io.agentscope.rag.simplefaq.health;

import io.agentscope.rag.simplefaq.config.SimpleRagProperties;
import io.agentscope.rag.simplefaq.faq.FaqIndexRegistry;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

@Component
public class FaqKnowledgeHealthIndicator implements HealthIndicator {

    private final FaqIndexRegistry registry;
    private final SimpleRagProperties properties;

    public FaqKnowledgeHealthIndicator(FaqIndexRegistry registry, SimpleRagProperties properties) {
        this.registry = registry;
        this.properties = properties;
    }

    @Override
    public Health health() {
        if (!properties.isEnabled()) {
            return Health.outOfService().withDetail("reason", "Simple RAG disabled").build();
        }

        if (registry.getLastError() != null) {
            return Health.down().withDetail("lastError", registry.getLastError()).build();
        }

        if (!registry.isReady()) {
            return Health.outOfService()
                    .withDetail("reason", "FAQ index not loaded")
                    .withDetail("hint", "Set DASHSCOPE_API_KEY and POST /api/v1/faq/reload")
                    .withDetail("dataLocation", properties.getFaq().getDataLocation())
                    .build();
        }

        return Health.up()
                .withDetail("faqItems", registry.getFaqItemCount())
                .withDetail("chunks", registry.getChunkCount())
                .withDetail("lastLoadedAt", registry.getLastLoadedAt())
                .withDetail("store", "InMemoryStore")
                .build();
    }
}
