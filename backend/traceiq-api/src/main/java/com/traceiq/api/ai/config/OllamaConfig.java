package com.traceiq.api.ai.config;

import java.net.http.HttpClient;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import org.springframework.http.client.JdkClientHttpRequestFactory;

@Configuration
public class OllamaConfig {

    @Bean
    public RestClient ollamaRestClient(
            RestClient.Builder builder,
            @Value("${ollama.base-url}") String baseUrl) {

        var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        var factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(Duration.ofSeconds(240));
        return builder
                .requestFactory(factory)
                .baseUrl(baseUrl)
                .build();
    }
}
