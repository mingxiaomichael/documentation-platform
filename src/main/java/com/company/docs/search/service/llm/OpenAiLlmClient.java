package com.company.docs.search.service.llm;

import com.company.docs.search.config.RagProperties;
import com.company.docs.search.service.SearchProviderException;
import java.util.List;
import java.util.Map;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;

public class OpenAiLlmClient implements LlmClient {

    private final RagProperties properties;
    private final RestClient restClient;

    public OpenAiLlmClient(RagProperties properties) {
        this.properties = properties;
        this.restClient = RestClient.builder()
                .baseUrl("https://api.openai.com/v1")
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + properties.getApiKey())
                .build();
    }

    @Override
    public String generate(String prompt) {
        if (properties.getApiKey() == null || properties.getApiKey().isBlank()) {
            return new FakeLlmClient().generate(prompt);
        }
        try {
            Map<String, Object> request = Map.of(
                    "model", properties.getLlmModel(),
                    "messages", List.of(
                            Map.of("role", "user", "content", prompt)
                    )
            );
            Map<String, Object> response = restClient.post()
                    .uri("/chat/completions")
                    .body(request)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {
                    });
            return parseContent(response);
        } catch (RuntimeException exception) {
            throw new SearchProviderException("LLM provider failure: " + exception.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private String parseContent(Map<String, Object> response) {
        Object choicesValue = response == null ? null : response.get("choices");
        if (!(choicesValue instanceof List<?> choices) || choices.isEmpty()) {
            throw new SearchProviderException("LLM provider response did not include choices");
        }
        Map<String, Object> choice = (Map<String, Object>) choices.get(0);
        Map<String, Object> message = (Map<String, Object>) choice.get("message");
        Object content = message == null ? null : message.get("content");
        if (!(content instanceof String answer) || answer.isBlank()) {
            throw new SearchProviderException("LLM provider response did not include answer content");
        }
        return answer;
    }
}
