package com.traceiq.api.ai.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class OllamaServiceTest {

    @Test
    void ollamaShouldReturnAssistantContent() {

        RestClient.Builder builder = RestClient.builder();

        MockRestServiceServer server =
                MockRestServiceServer.bindTo(builder).build();

        RestClient restClient =
                builder.baseUrl("http://localhost").build();

        OllamaService ollamaService =
                new OllamaService(restClient, "llama3.2");

        server.expect(requestTo("http://localhost/api/chat"))
                .andExpect(method(POST))
                .andRespond(withSuccess(
                        """
                        {
                          "message": {
                            "role": "assistant",
                            "content": "HTTP 500 means the server encountered an internal error."
                          }
                        }
                        """,
                        MediaType.APPLICATION_JSON
                ));

        String response =
                ollamaService.analyze(
                        "Explain HTTP 500 error in one sentence."
                );

        assertEquals(
                "HTTP 500 means the server encountered an internal error.",
                response
        );

        server.verify();
    }
}