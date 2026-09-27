package com.traceiq.api.ai.dto;

public class OllamaChatResponse {

    private String model;
    private OllamaMessage message;
    private boolean done;

    public OllamaChatResponse() {
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public OllamaMessage getMessage() {
        return message;
    }

    public void setMessage(OllamaMessage message) {
        this.message = message;
    }

    public boolean isDone() {
        return done;
    }

    public void setDone(boolean done) {
        this.done = done;
    }
}