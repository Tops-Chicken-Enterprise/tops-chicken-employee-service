package com.topschicken.employeeservice.entity.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Set;

@Getter
@RequiredArgsConstructor
public enum FileCategory {

    PROFILE_IMAGE(
            "profile", 2 * 1024 * 1024L, Set.of("image/jpeg", "image/png", "image/webp")
    ),
    DOCUMENT("documents",
            5 * 1024 * 1024L, Set.of("application/pdf", "image/jpeg", "image/png", "image/webp")
    ),
    MEDICAL_REPORT("medical",
            5 * 1024 * 1024L, Set.of("application/pdf", "image/jpeg", "image/png", "image/webp")
    ),
    VACCINATION_CERT("vaccinations",
            5 * 1024 * 1024L, Set.of("application/pdf", "image/jpeg", "image/png", "image/webp")
    );

    private final String folderName;
    private final long maxFileSizeBytes;
    private final Set<String> allowedContentTypes;
}

