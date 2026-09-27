package com.traceiq.api.kafka.event;

public class AnalysisRequestedEvent {

    private Long analysisId;
    private Long userId;

    private String method;
    private String url;
    private Integer statusCode;

    private String requestBody;
    private String responseBody;

    public AnalysisRequestedEvent() {
    }

    public AnalysisRequestedEvent(
            Long analysisId,
            Long userId,
            String method,
            String url,
            Integer statusCode,
            String requestBody,
            String responseBody) {

        this.analysisId = analysisId;
        this.userId = userId;
        this.method = method;
        this.url = url;
        this.statusCode = statusCode;
        this.requestBody = requestBody;
        this.responseBody = responseBody;
    }

    public Long getAnalysisId() {
        return analysisId;
    }

    public void setAnalysisId(Long analysisId) {
        this.analysisId = analysisId;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getMethod() {
        return method;
    }

    public void setMethod(String method) {
        this.method = method;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public Integer getStatusCode() {
        return statusCode;
    }

    public void setStatusCode(Integer statusCode) {
        this.statusCode = statusCode;
    }

    public String getRequestBody() {
        return requestBody;
    }

    public void setRequestBody(String requestBody) {
        this.requestBody = requestBody;
    }

    public String getResponseBody() {
        return responseBody;
    }

    public void setResponseBody(String responseBody) {
        this.responseBody = responseBody;
    }
}