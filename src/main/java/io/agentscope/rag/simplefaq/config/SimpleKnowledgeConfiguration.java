package io.agentscope.rag.simplefaq.config;

import io.agentscope.core.embedding.EmbeddingModel;
import io.agentscope.core.embedding.dashscope.DashScopeTextEmbedding;
import io.agentscope.core.rag.Knowledge;
import io.agentscope.core.rag.knowledge.SimpleKnowledge;
import io.agentscope.core.rag.model.RetrieveConfig;
import io.agentscope.core.rag.reader.SplitStrategy;
import io.agentscope.core.rag.reader.TextReader;
import io.agentscope.core.rag.store.InMemoryStore;
import io.agentscope.core.rag.store.VDBStoreBase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(prefix = "agentscope.rag.simple", name = "enabled", havingValue = "true", matchIfMissing = true)
public class SimpleKnowledgeConfiguration {

    private static final Logger log = LoggerFactory.getLogger(SimpleKnowledgeConfiguration.class);

    @Bean
    public EmbeddingModel faqEmbeddingModel(SimpleRagProperties properties) {
        SimpleRagProperties.EmbeddingProperties embedding = properties.getEmbedding();
        log.info(
                "Creating DashScope embedding model: model={}, dimensions={}",
                embedding.getModelName(),
                embedding.getDimensions());
        return DashScopeTextEmbedding.builder()
                .apiKey(embedding.getApiKey())
                .modelName(embedding.getModelName())
                .dimensions(embedding.getDimensions())
                .build();
    }

    @Bean
    public VDBStoreBase faqInMemoryStore(SimpleRagProperties properties) {
        int dimensions = properties.getEmbedding().getDimensions();
        log.info("Creating InMemoryStore with dimensions={}", dimensions);
        return InMemoryStore.builder().dimensions(dimensions).build();
    }

    @Bean
    public SimpleKnowledge faqSimpleKnowledge(EmbeddingModel faqEmbeddingModel, VDBStoreBase faqInMemoryStore) {
        return SimpleKnowledge.builder()
                .embeddingModel(faqEmbeddingModel)
                .embeddingStore(faqInMemoryStore)
                .build();
    }

    @Bean
    public Knowledge faqKnowledge(SimpleKnowledge faqSimpleKnowledge) {
        return faqSimpleKnowledge;
    }

    @Bean
    public TextReader faqTextReader(SimpleRagProperties properties) {
        SimpleRagProperties.ReaderProperties reader = properties.getReader();
        SplitStrategy strategy = reader.getSplitStrategy() != null ? reader.getSplitStrategy() : SplitStrategy.PARAGRAPH;
        return new TextReader(reader.getChunkSize(), strategy, reader.getChunkOverlap());
    }

    @Bean
    public RetrieveConfig faqDefaultRetrieveConfig(SimpleRagProperties properties) {
        SimpleRagProperties.RetrieveProperties retrieve = properties.getRetrieve();
        return RetrieveConfig.builder()
                .limit(retrieve.getLimit())
                .scoreThreshold(retrieve.getScoreThreshold())
                .build();
    }
}
