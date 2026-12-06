package com.traceiq.api.kafka.producer;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import java.util.concurrent.CompletableFuture;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;

import com.traceiq.api.kafka.event.AnalysisRequestedEvent;

@Service
public class AnalysisProducer {

    private final String topic;
    private final KafkaTemplate<String, AnalysisRequestedEvent> kafkaTemplate;

    public AnalysisProducer(
            KafkaTemplate<String, AnalysisRequestedEvent> kafkaTemplate,
            @Value("${traceiq.kafka.analysis-topic:traceiq.analysis.requested}") String topic) {
        this.kafkaTemplate = kafkaTemplate;
        this.topic = topic;
    }

    public void sendAnalysisRequest(
            AnalysisRequestedEvent event) {

        publish(event);
    }

    public CompletableFuture<SendResult<String, AnalysisRequestedEvent>> publish(AnalysisRequestedEvent event) {
        return kafkaTemplate.send(
                topic,
                event.getAnalysisId().toString(),
                event
        );
    }
}
