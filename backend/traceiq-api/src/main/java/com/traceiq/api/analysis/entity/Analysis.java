package com.traceiq.api.analysis.entity;

import java.time.LocalDateTime;

import com.traceiq.api.user.entity.User;
import com.traceiq.api.diagnostics.DiagnosticEvent;
import com.traceiq.api.investigation.InvestigationInput;
import com.traceiq.api.investigation.InvestigationProcessor.Report;
import com.traceiq.api.diagnostics.DiagnosticReport;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "analyses")
public class Analysis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private String method;

    @Column(nullable = false, length = 1000)
    private String url;

    @Column(nullable = false)
    private Integer statusCode;

    @Column(columnDefinition = "TEXT")
    private String requestBody;

    @Column(columnDefinition = "TEXT")
    private String responseBody;

    @JdbcTypeCode(SqlTypes.JSON)
    private DiagnosticEvent diagnosticEvent;

    @JdbcTypeCode(SqlTypes.JSON)
    private DiagnosticReport diagnosticReport;

    @JdbcTypeCode(SqlTypes.JSON)
    private InvestigationInput investigationInput;

    @JdbcTypeCode(SqlTypes.JSON)
    private Report investigationReport;
    private String investigationStage;
    private String investigationError;

    public String getInvestigationStage() { return investigationStage; }
    public void setInvestigationStage(String stage) { investigationStage = stage; }
    public String getInvestigationError() { return investigationError; }
    public void setInvestigationError(String error) { investigationError = error; }

    public InvestigationInput getInvestigationInput() { return investigationInput; }
    public void setInvestigationInput(InvestigationInput input) { investigationInput = input; }
    public Report getInvestigationReport() { return investigationReport; }
    public void setInvestigationReport(Report report) { investigationReport = report; }

    public DiagnosticEvent getDiagnosticEvent() {
        return diagnosticEvent;
    }

    public void setDiagnosticEvent(DiagnosticEvent diagnosticEvent) {
        this.diagnosticEvent = diagnosticEvent;
    }

    public DiagnosticReport getDiagnosticReport() {
        return diagnosticReport;
    }

    public void setDiagnosticReport(DiagnosticReport diagnosticReport) {
        this.diagnosticReport = diagnosticReport;
    }

    @Column
    private String errorType;

    @Column
    private String summary;

    @Column(columnDefinition = "TEXT")
    private String possibleCause;

    @Column(columnDefinition = "TEXT")
    private String suggestedFix;

    @Column
    private String severity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AnalysisStatus status;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    // Getters and Setters

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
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

    public String getErrorType() {
        return errorType;
    }

    public void setErrorType(String errorType) {
        this.errorType = errorType;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public String getPossibleCause() {
        return possibleCause;
    }

    public void setPossibleCause(String possibleCause) {
        this.possibleCause = possibleCause;
    }

    public String getSuggestedFix() {
        return suggestedFix;
    }

    public void setSuggestedFix(String suggestedFix) {
        this.suggestedFix = suggestedFix;
    }

    public String getSeverity() {
        return severity;
    }

    public void setSeverity(String severity) {
        this.severity = severity;
    }

    public AnalysisStatus getStatus() {
        return status;
    }

    public void setStatus(AnalysisStatus status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
