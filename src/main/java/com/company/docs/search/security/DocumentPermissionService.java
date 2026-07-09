package com.company.docs.search.security;

import java.util.UUID;

public interface DocumentPermissionService {

    boolean canRead(UUID userId, UUID documentId);
}
