package io.agentscope.rag.simplefaq.faq;

import io.agentscope.rag.simplefaq.config.SimpleRagProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(100)
@ConditionalOnProperty(prefix = "agentscope.rag.simple.faq", name = "bootstrap-on-startup", havingValue = "true", matchIfMissing = true)
public class FaqBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(FaqBootstrapRunner.class);

    private final FaqKnowledgeLoader loader;
    private final SimpleRagProperties properties;

    public FaqBootstrapRunner(FaqKnowledgeLoader loader, SimpleRagProperties properties) {
        this.loader = loader;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (isPlaceholderKey(properties.getEmbedding().getApiKey())) {
            log.warn(
                    "Skip FAQ bootstrap: embedding API key is placeholder. "
                            + "Set DASHSCOPE_API_KEY and restart, or POST /api/v1/faq/reload after configuration.");
            return;
        }
        loader.load();
    }

    private boolean isPlaceholderKey(String apiKey) {
        if (apiKey == null) {
            return true;
        }
        String lower = apiKey.toLowerCase();
        return lower.contains("your-") || lower.contains("sk-your");
    }
}
