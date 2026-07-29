package com.company.docs.search.service;

import com.company.docs.search.dto.SemanticSearchResultDto;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class KeywordSearchService {

    private final JdbcTemplate jdbcTemplate;

    public KeywordSearchService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<SemanticSearchResultDto> search(String query, String docType, int topK) {
        String sql = """
                SELECT
                  id,
                  document_id,
                  chunk_index,
                  title,
                  content,
                  doc_type,
                  ts_rank_cd(
                    to_tsvector('english', coalesce(title, '') || ' ' || coalesce(content, '')),
                    plainto_tsquery('english', ?)
                  ) AS keyword_score
                FROM document_chunks
                WHERE to_tsvector('english', coalesce(title, '') || ' ' || coalesce(content, ''))
                      @@ plainto_tsquery('english', ?)
                  AND (CAST(? AS varchar) IS NULL OR doc_type = ?)
                ORDER BY keyword_score DESC
                LIMIT ?
                """;
        String normalizedDocType = StringUtils.hasText(docType) ? docType.trim() : null;
        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new SemanticSearchResultDto(
                        UUID.fromString(rs.getString("document_id")),
                        rs.getLong("id"),
                        rs.getInt("chunk_index"),
                        rs.getString("title"),
                        rs.getString("content"),
                        rs.getString("doc_type"),
                        0.0,
                        rs.getDouble("keyword_score"),
                        rs.getDouble("keyword_score")
                ),
                query,
                query,
                normalizedDocType,
                normalizedDocType,
                topK
        );
    }
}
