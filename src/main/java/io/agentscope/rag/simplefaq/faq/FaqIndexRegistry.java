package io.agentscope.rag.simplefaq.faq;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.stereotype.Component;

@Component
public class FaqIndexRegistry {

    private final AtomicInteger faqItemCount = new AtomicInteger(0);
    private final AtomicInteger chunkCount = new AtomicInteger(0);
    private final AtomicReference<Instant> lastLoadedAt = new AtomicReference<>();
    private final AtomicReference<String> lastError = new AtomicReference<>();

    public void recordSuccess(int items, int chunks) {
        faqItemCount.set(items);
        chunkCount.set(chunks);
        lastLoadedAt.set(Instant.now());
        lastError.set(null);
    }

    public void recordFailure(String error) {
        lastError.set(error);
    }

    public int getFaqItemCount() {
        return faqItemCount.get();
    }

    public int getChunkCount() {
        return chunkCount.get();
    }

    public Instant getLastLoadedAt() {
        return lastLoadedAt.get();
    }

    public String getLastError() {
        return lastError.get();
    }

    public boolean isReady() {
        return chunkCount.get() > 0 && lastError.get() == null;
    }
}
