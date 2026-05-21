package io.agentscope.rag.simplefaq.web.dto;

public class ChatResponse {

    private final String reply;
    private final String sessionId;

    public ChatResponse(String reply, String sessionId) {
        this.reply = reply;
        this.sessionId = sessionId;
    }

    public String getReply() {
        return reply;
    }

    public String getSessionId() {
        return sessionId;
    }
}
