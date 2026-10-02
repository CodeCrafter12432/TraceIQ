package com.traceiq.api.kafka.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.traceiq.api.kafka.event.AnalysisRequestedEvent;
import com.traceiq.api.kafka.producer.AnalysisProducer;

@RestController
@RequestMapping("/api/v1/kafka")
public class KafkaTestController {

    private final AnalysisProducer analysisProducer;

    public KafkaTestController(AnalysisProducer analysisProducer) {
        this.analysisProducer = analysisProducer;
    }

    @PostMapping("/test/{analysisId}")
    public ResponseEntity<String> testKafka(
            @PathVariable Long analysisId) {

        AnalysisRequestedEvent event =
                new AnalysisRequestedEvent(analysisId);

        analysisProducer.sendAnalysisRequest(event);

        return ResponseEntity.ok(
                "Kafka event sent for analysis ID: " + analysisId
        );
    }
}