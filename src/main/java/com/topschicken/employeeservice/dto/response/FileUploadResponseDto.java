package com.topschicken.employeeservice.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileUploadResponseDto {
    private String blobPath;
    private String previewUrl;
    private String originalFileName;
    private String contentType;
    private long size;
    private long expiresInMinutes;
}