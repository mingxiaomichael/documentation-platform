package com.company.docs.search.repository;

import com.company.docs.search.dto.SemanticSearchResultDto;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class VectorSearchRepository {

    private final JdbcTemplate jdbcTemplate;

    public VectorSearchRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<SemanticSearchResultDto> searchSimilar(float[] queryEmbedding, String docType, int topK) {
        String sql = """
                SELECT
                  id,
                  document_id,
                  chunk_index,
                  title,
                  content,
                  doc_type,
                  1 - (embedding <=> CAST(? AS vector)) AS similarity
                FROM document_chunks
                WHERE embedding IS NOT NULL
                  AND (CAST(? AS varchar) IS NULL OR doc_type = ?)
                ORDER BY embedding <=> CAST(? AS vector)
                LIMIT ?
                """;
        String vector = toPgVector(queryEmbedding);
        String normalizedDocType = org.springframework.util.StringUtils.hasText(docType) ? docType : null;
        return jdbcTemplate.query(
                sql,
                this::mapResult,
                vector,
                normalizedDocType,
                normalizedDocType,
                vector,
                topK
        );
    }

    public void updateEmbedding(Long chunkId, float[] embedding) {
        jdbcTemplate.update(
                "UPDATE document_chunks SET embedding = CAST(? AS vector), updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                toPgVector(embedding),
                chunkId
        );
    }

    public String toPgVector(float[] embedding) {
        StringBuilder builder = new StringBuilder("[");
        for (int i = 0; i < embedding.length; i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append(embedding[i]);
        }
        return builder.append(']').toString();
    }

    private SemanticSearchResultDto mapResult(ResultSet rs, int rowNum) throws SQLException {
        return new SemanticSearchResultDto(
                UUID.fromString(rs.getString("document_id")),
                rs.getLong("id"),
                rs.getInt("chunk_index"),
                rs.getString("title"),
                rs.getString("content"),
                rs.getString("doc_type"),
                rs.getDouble("similarity"),
                0.0,
                rs.getDouble("similarity")
        );
    }
}
