package com.stockpulse.ai;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** HTTP for Gemini, Groq and a LiteLLM proxy. Returns the model's raw text, or throws on any failure. */
@Component
public class LLMGateway {

    private final String provider;
    private final String apiKey;
    private final String model;
    private final String product;
    private final RestClient http;

    public LLMGateway(@Value("${llm.provider}") String provider, @Value("${llm.api-key}") String apiKey,
                      @Value("${llm.model}") String model, @Value("${llm.base-url}") String baseUrl,
                      @Value("${llm.product}") String product, @Value("${llm.timeout}") Duration timeout) {
        this.provider = provider;
        this.apiKey = apiKey;
        this.model = model;
        this.product = product;
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory();
        factory.setReadTimeout(timeout); // covers the whole exchange, connecting included
        this.http = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    public String callLLM(String prompt) {
        if (apiKey.isBlank()) {
            throw new IllegalStateException("LLM_API_KEY is not set");
        }
        return switch (provider) {
            case "gemini" -> callGemini(prompt);
            case "groq" -> callOpenAiStyle(prompt, "/openai/v1/chat/completions");
            case "litellm" -> callOpenAiStyle(prompt, "/v1/chat/completions");
            default -> throw new IllegalStateException("Unknown LLM provider: " + provider);
        };
    }

    private String callGemini(String prompt) {
        // Key goes in a header, not ?key=, so it cannot leak into logged URLs. Minimal thinking keeps us inside the timeout.
        return http.post().uri("/v1beta/models/{model}:generateContent", model)
                .header("x-goog-api-key", apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))),
                        "generationConfig", Map.of(
                                "responseMimeType", "application/json",
                                "thinkingConfig", Map.of("thinkingLevel", "MINIMAL"))))
                .retrieve().body(JsonNode.class)
                .at("/candidates/0/content/parts/0/text").asText();
    }

    private String callOpenAiStyle(String prompt, String path) {
        return http.post().uri(path)
                .headers(h -> {
                    h.setBearerAuth(apiKey);
                    if (!product.isBlank()) {
                        h.set("product", product); // required by our LiteLLM proxy
                    }
                })
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "model", model,
                        "messages", List.of(Map.of("role", "user", "content", prompt)),
                        "response_format", Map.of("type", "json_object")))
                .retrieve().body(JsonNode.class)
                .at("/choices/0/message/content").asText();
    }
}
