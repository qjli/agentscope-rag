package io.agentscope.rag.simplefaq.web.dto;

import java.util.List;

public class RetrieveResponse {

    private String query;
    private int count;
    private List<DocumentDto> documents;

    public RetrieveResponse(String query, List<DocumentDto> documents) {
        this.query = query;
        this.documents = documents;
        this.count = documents != null ? documents.size() : 0;
    }

    public String getQuery() {
        return query;
    }

    public int getCount() {
        return count;
    }

    public List<DocumentDto> getDocuments() {
        return documents;
    }
}
