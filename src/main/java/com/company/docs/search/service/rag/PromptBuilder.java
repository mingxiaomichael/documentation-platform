package com.company.docs.search.service.rag;

import com.company.docs.search.config.RagProperties;
import com.company.docs.search.dto.SemanticSearchResultDto;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class PromptBuilder {

    private final RagProperties properties;

    public PromptBuilder(RagProperties properties) {
        this.properties = properties;
    }

    public String build(String question, List<SemanticSearchResultDto> chunks) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("""
                System:
                You are an internal documentation assistant.
                Answer the question using only the provided context.
                If the answer is not in the context, say you do not know.
                Always include citations.

                Context:
                """);
        int citation = 1;
        for (SemanticSearchResultDto chunk : chunks) {
            String section = """
                    
                    [%d] Title: %s
                    Document ID: %s
                    Chunk ID: %s
                    Content: %s
                    """.formatted(
                    citation,
                    chunk.title(),
                    chunk.documentId(),
                    chunk.chunkId(),
                    chunk.content()
            );
            if (prompt.length() + section.length() > properties.getMaxContextLength()) {
                break;
            }
            prompt.append(section);
            citation++;
        }
        prompt.append("""

                Question:
                """).append(question).append("""

                Answer:
                """);
        return prompt.toString();
    }
}
