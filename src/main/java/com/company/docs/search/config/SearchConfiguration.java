package com.company.docs.search.config;

import com.company.docs.search.service.embedding.EmbeddingService;
import com.company.docs.search.service.embedding.FakeEmbeddingService;
import com.company.docs.search.service.embedding.OpenAiEmbeddingService;
import com.company.docs.search.service.llm.FakeLlmClient;
import com.company.docs.search.service.llm.LlmClient;
import com.company.docs.search.service.llm.OpenAiLlmClient;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

@Configuration
@EnableConfigurationProperties({
        EmbeddingProperties.class,
        ChunkingProperties.class,
        HybridSearchProperties.class,
        RagProperties.class
})
public class SearchConfiguration {

    @Bean
    EmbeddingService embeddingService(EmbeddingProperties properties) {
        if ("openai".equalsIgnoreCase(properties.getProvider()) && StringUtils.hasText(properties.getApiKey())) {
            return new OpenAiEmbeddingService(properties);
        }
        return new FakeEmbeddingService(properties.getDimension());
    }

    @Bean
    LlmClient llmClient(RagProperties properties) {
        if ("openai".equalsIgnoreCase(properties.getLlmProvider()) && StringUtils.hasText(properties.getApiKey())) {
            return new OpenAiLlmClient(properties);
        }
        return new FakeLlmClient();
    }
}
