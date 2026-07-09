package com.company.docs.search.service.rag;

import static org.assertj.core.api.Assertions.assertThat;

import com.company.docs.search.config.RagProperties;
import com.company.docs.search.dto.SemanticSearchResultDto;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PromptBuilderTest {

    @Test
    void buildsPromptWithContextAndCitations() {
        PromptBuilder builder = new PromptBuilder(new RagProperties());
        UUID documentId = UUID.randomUUID();

        String prompt = builder.build("How do I rollback?", List.of(new SemanticSearchResultDto(
                documentId,
                42L,
                0,
                "Deployment Guide",
                "Rollback by restoring the previous release.",
                "DEPLOYMENT",
                0.9,
                0.0,
                0.9
        )));

        assertThat(prompt).contains("You are an internal documentation assistant");
        assertThat(prompt).contains("[1] Title: Deployment Guide");
        assertThat(prompt).contains("Question:");
        assertThat(prompt).contains("How do I rollback?");
    }
}
