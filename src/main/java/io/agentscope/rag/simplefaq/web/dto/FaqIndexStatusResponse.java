package io.agentscope.rag.simplefaq.web.dto;

import java.time.Instant;

public class FaqIndexStatusResponse {

    private final boolean ready;
    private final int faqItemCount;
    private final int chunkCount;
    private final Instant lastLoadedAt;
    private final String lastError;
    private final String dataLocation;

    public FaqIndexStatusResponse(
            boolean ready,
            int faqItemCount,
            int chunkCount,
            Instant lastLoadedAt,
            String lastError,
            String dataLocation) {
        this.ready = ready;
        this.faqItemCount = faqItemCount;
        this.chunkCount = chunkCount;
        this.lastLoadedAt = lastLoadedAt;
        this.lastError = lastError;
        this.dataLocation = dataLocation;
    }

    public boolean isReady() {
        return ready;
    }

    public int getFaqItemCount() {
        return faqItemCount;
    }

    public int getChunkCount() {
        return chunkCount;
    }

    public Instant getLastLoadedAt() {
        return lastLoadedAt;
    }

    public String getLastError() {
        return lastError;
    }

    public String getDataLocation() {
        return dataLocation;
    }
}
