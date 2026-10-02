package com.traceiq.api.kafka.producer;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import com.traceiq.api.kafka.event.AnalysisRequestedEvent;

@Service
public class AnalysisProducer {

    private static final String TOPIC =
            "traceiq.analysis.requested";

    private final KafkaTemplate<String, AnalysisRequestedEvent> kafkaTemplate;

    public AnalysisProducer(
            KafkaTemplate<String, AnalysisRequestedEvent> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void sendAnalysisRequest(
            AnalysisRequestedEvent event) {

        kafkaTemplate.send(
                TOPIC,
                event.getAnalysisId().toString(),
                event
        );
    }
}