package com.company.docs.search.service.embedding;

import com.company.docs.search.config.EmbeddingProperties;
import com.company.docs.search.service.SearchProviderException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;

public class OpenAiEmbeddingService implements EmbeddingService {

    private final EmbeddingProperties properties;
    private final FakeEmbeddingService fallback;
    private final RestClient restClient;

    public OpenAiEmbeddingService(EmbeddingProperties properties) {
        this.properties = properties;
        this.fallback = new FakeEmbeddingService(properties.getDimension());
        this.restClient = RestClient.builder()
                .baseUrl("https://api.openai.com/v1")
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + properties.getApiKey())
                .build();
    }

    @Override
    public float[] embed(String text) {
        return embedBatch(List.of(text)).get(0);
    }

    @Override
    public List<float[]> embedBatch(List<String> texts) {
        if (texts.isEmpty()) {
            return List.of();
        }
        if (properties.getApiKey() == null || properties.getApiKey().isBlank()) {
            return fallback.embedBatch(texts);
        }
        try {
            Map<String, Object> request = new LinkedHashMap<>();
            request.put("model", properties.getModel());
            request.put("input", texts);
            request.put("dimensions", properties.getDimension());
            Map<String, Object> response = restClient.post()
                    .uri("/embeddings")
                    .body(request)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {
                    });
            return parseEmbeddings(response);
        } catch (RuntimeException exception) {
            throw new SearchProviderException("Embedding provider failure: " + exception.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private List<float[]> parseEmbeddings(Map<String, Object> response) {
        Object dataValue = response == null ? null : response.get("data");
        if (!(dataValue instanceof List<?> data)) {
            throw new SearchProviderException("Embedding provider response did not include data");
        }
        List<float[]> embeddings = new ArrayList<>(data.size());
        for (Object item : data) {
            Map<String, Object> row = (Map<String, Object>) item;
            List<Number> values = (List<Number>) row.get("embedding");
            float[] embedding = new float[values.size()];
            for (int i = 0; i < values.size(); i++) {
                embedding[i] = values.get(i).floatValue();
            }
            embeddings.add(embedding);
        }
        return embeddings;
    }
}
