package com.traceiq.api.kafka.event;

public class AnalysisRequestedEvent {

    private Long analysisId;

    public AnalysisRequestedEvent() {
    }

    public AnalysisRequestedEvent(Long analysisId) {
        this.analysisId = analysisId;
    }

    public Long getAnalysisId() {
        return analysisId;
    }

    public void setAnalysisId(Long analysisId) {
        this.analysisId = analysisId;
    }
}