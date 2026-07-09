package com.company.docs.search.service;

import com.company.docs.exception.ApiException;
import org.springframework.http.HttpStatus;

public class SearchValidationException extends ApiException {

    public SearchValidationException(String message) {
        super(HttpStatus.BAD_REQUEST, "SEARCH_VALIDATION_FAILED", message);
    }
}
