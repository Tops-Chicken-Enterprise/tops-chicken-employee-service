package com.topschicken.employeeservice.entity.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Set;

@Getter
@RequiredArgsConstructor
public enum FileCategory {

    PROFILE_IMAGE("profile", Set.of("image/jpeg", "image/png", "image/webp")),
    DOCUMENT("documents", Set.of("application/pdf", "image/jpeg", "image/png", "image/webp")),
    MEDICAL_REPORT("medical", Set.of("application/pdf", "image/jpeg", "image/png", "image/webp")),
    VACCINATION_CERT("vaccinations", Set.of("application/pdf", "image/jpeg", "image/png", "image/webp"));

    private final String folderName;
    private final Set<String> allowedContentTypes;
}