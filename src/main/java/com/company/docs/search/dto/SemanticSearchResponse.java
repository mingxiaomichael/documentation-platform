package com.company.docs.search.dto;

import java.util.List;

public record SemanticSearchResponse(List<SemanticSearchResultDto> results) {
}
