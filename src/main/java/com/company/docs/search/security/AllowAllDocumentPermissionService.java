package com.company.docs.search.security;

import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class AllowAllDocumentPermissionService implements DocumentPermissionService {

    @Override
    public boolean canRead(UUID userId, UUID documentId) {
        return true;
    }
}
