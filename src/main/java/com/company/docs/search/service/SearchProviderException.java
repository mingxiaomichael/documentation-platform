package com.company.docs.search.service;

import com.company.docs.exception.ApiException;
import org.springframework.http.HttpStatus;

public class SearchProviderException extends ApiException {

    public SearchProviderException(String message) {
        super(HttpStatus.BAD_GATEWAY, "SEARCH_PROVIDER_FAILURE", message);
    }
}
