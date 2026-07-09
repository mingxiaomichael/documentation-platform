package com.company.docs.search.service.embedding;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class FakeEmbeddingServiceTest {

    @Test
    void returnsDeterministicNormalizedVector() {
        FakeEmbeddingService service = new FakeEmbeddingService(1536);

        float[] first = service.embed("rollback deployment");
        float[] second = service.embed("rollback deployment");

        assertThat(first).hasSize(1536);
        assertThat(first).containsExactly(second);
        double norm = 0.0;
        for (float value : first) {
            norm += value * value;
        }
        assertThat(Math.sqrt(norm)).isCloseTo(1.0, org.assertj.core.data.Offset.offset(0.0001));
    }
}
