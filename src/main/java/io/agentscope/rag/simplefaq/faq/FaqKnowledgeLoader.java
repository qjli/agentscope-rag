package io.agentscope.rag.simplefaq.faq;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.agentscope.core.rag.Knowledge;
import io.agentscope.core.rag.model.Document;
import io.agentscope.core.rag.reader.ReaderInput;
import io.agentscope.core.rag.reader.TextReader;
import io.agentscope.core.rag.store.InMemoryStore;
import io.agentscope.core.rag.store.VDBStoreBase;
import io.agentscope.rag.simplefaq.config.SimpleRagProperties;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;

@Component
public class FaqKnowledgeLoader {

    private static final Logger log = LoggerFactory.getLogger(FaqKnowledgeLoader.class);

    private final Knowledge faqKnowledge;
    private final VDBStoreBase faqInMemoryStore;
    private final TextReader faqTextReader;
    private final SimpleRagProperties properties;
    private final ResourceLoader resourceLoader;
    private final FaqIndexRegistry registry;
    private final ObjectMapper objectMapper;

    public FaqKnowledgeLoader(
            Knowledge faqKnowledge,
            VDBStoreBase faqInMemoryStore,
            TextReader faqTextReader,
            SimpleRagProperties properties,
            ResourceLoader resourceLoader,
            FaqIndexRegistry registry,
            ObjectMapper objectMapper) {
        this.faqKnowledge = faqKnowledge;
        this.faqInMemoryStore = faqInMemoryStore;
        this.faqTextReader = faqTextReader;
        this.properties = properties;
        this.resourceLoader = resourceLoader;
        this.registry = registry;
        this.objectMapper = objectMapper;
    }

    public synchronized LoadResult load() {
        return load(true);
    }

    public synchronized LoadResult reload() {
        return load(true);
    }

    private synchronized LoadResult load(boolean clearStore) {
        String location = properties.getFaq().getDataLocation();
        try {
            if (clearStore) {
                clearVectorStore();
            }
            List<FaqItem> items = readFaqItems(location);
            if (items.isEmpty()) {
                throw new IllegalStateException("FAQ data is empty: " + location);
            }

            int totalChunks = 0;
            for (FaqItem item : items) {
                validateItem(item);
                List<Document> chunks =
                        faqTextReader.read(ReaderInput.fromString(item.toKnowledgeText())).block();
                if (chunks == null || chunks.isEmpty()) {
                    log.warn("FAQ item produced no chunks: id={}", item.getId());
                    continue;
                }
                faqKnowledge.addDocuments(chunks).block();
                totalChunks += chunks.size();
            }

            registry.recordSuccess(items.size(), totalChunks);
            log.info("FAQ knowledge loaded: items={}, chunks={}, location={}", items.size(), totalChunks, location);
            return new LoadResult(items.size(), totalChunks, location);
        } catch (Exception ex) {
            String message = "Failed to load FAQ: " + ex.getMessage();
            registry.recordFailure(message);
            log.error(message, ex);
            throw new FaqLoadException(message, ex);
        }
    }

    private List<FaqItem> readFaqItems(String location) throws IOException {
        Resource resource = resourceLoader.getResource(location);
        if (!resource.exists()) {
            throw new IOException("FAQ resource not found: " + location);
        }
        try (InputStream in = resource.getInputStream()) {
            String json = StreamUtils.copyToString(in, StandardCharsets.UTF_8);
            List<FaqItem> items = objectMapper.readValue(json, new TypeReference<List<FaqItem>>() {});
            return items != null ? items : List.of();
        }
    }

    private void clearVectorStore() {
        if (faqInMemoryStore instanceof InMemoryStore inMemoryStore) {
            inMemoryStore.clear();
            log.debug("InMemoryStore cleared before FAQ load");
        }
    }

    private void validateItem(FaqItem item) {
        if (item.getId() == null || item.getId().isBlank()) {
            throw new IllegalArgumentException("FAQ item id is required");
        }
        if (item.getQuestion() == null || item.getQuestion().isBlank()) {
            throw new IllegalArgumentException("FAQ item question is required: id=" + item.getId());
        }
        if (item.getAnswer() == null || item.getAnswer().isBlank()) {
            throw new IllegalArgumentException("FAQ item answer is required: id=" + item.getId());
        }
    }

    public record LoadResult(int itemCount, int chunkCount, String location) {}

    public static class FaqLoadException extends RuntimeException {
        public FaqLoadException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
