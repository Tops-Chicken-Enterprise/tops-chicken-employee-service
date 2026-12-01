package com.topschicken.employeeservice.service.integration;

import com.azure.storage.blob.BlobClient;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.models.BlobHttpHeaders;
import com.azure.storage.blob.sas.BlobSasPermission;
import com.azure.storage.blob.sas.BlobServiceSasSignatureValues;
import com.topschicken.employeeservice.dto.response.FileUploadResponseDto;
import com.topschicken.employeeservice.entity.enums.FileCategory;
import com.topschicken.employeeservice.exception.BusinessValidationException;
import com.topschicken.employeeservice.exception.FileStorageException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
public class AzureBlobStorageService {

    private final ObjectProvider<BlobContainerClient> containerClientProvider;

    @Value("${azure.storage.sas-expiry-minutes:15}")
    private long sasExpiryMinutes;

    private static final Map<String, String> CONTENT_TYPE_TO_EXT = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png",
            "image/webp", "webp",
            "application/pdf", "pdf"
    );

    public AzureBlobStorageService(ObjectProvider<BlobContainerClient> containerClientProvider) {
        this.containerClientProvider = containerClientProvider;
    }

    public FileUploadResponseDto uploadFile(MultipartFile file, String empCode, FileCategory category) {
        validateFile(file, category);
        BlobContainerClient containerClient = getContainerClientOrThrow();

        String contentType = file.getContentType();
        String extension = CONTENT_TYPE_TO_EXT.getOrDefault(contentType, "bin");
        String sanitizedEmpCode = empCode.trim().replaceAll("[^a-zA-Z0-9_-]", "");
        String blobPath = String.format("employees/%s/%s/%s.%s",
                sanitizedEmpCode, category.getFolderName(), UUID.randomUUID(), extension);

        try {
            BlobClient blobClient = containerClient.getBlobClient(blobPath);
            BlobHttpHeaders headers = new BlobHttpHeaders().setContentType(contentType);

            blobClient.upload(file.getInputStream(), file.getSize(), true);
            blobClient.setHttpHeaders(headers);

            log.info("Successfully uploaded file to Azure Blob Storage: {}", blobPath);

            String previewUrl = generateReadOnlySasUrl(blobPath);

            return FileUploadResponseDto.builder()
                    .blobPath(blobPath)
                    .previewUrl(previewUrl)
                    .originalFileName(file.getOriginalFilename())
                    .contentType(contentType)
                    .size(file.getSize())
                    .expiresInMinutes(sasExpiryMinutes)
                    .build();

        } catch (IOException ex) {
            throw new FileStorageException("Failed to read uploaded file stream", ex);
        } catch (Exception ex) {
            throw new FileStorageException("Failed to upload file to Azure Blob Storage", ex);
        }
    }

    public String generateReadOnlySasUrl(String blobPath) {
        if (blobPath == null || blobPath.isBlank()) {
            return null;
        }

        BlobContainerClient containerClient = containerClientProvider.getIfAvailable();
        if (containerClient == null) {
            log.warn("Azure BlobContainerClient is not configured. Returning raw blobPath.");
            return blobPath;
        }

        try {
            BlobClient blobClient = containerClient.getBlobClient(blobPath);
            BlobSasPermission permission = new BlobSasPermission().setReadPermission(true);
            OffsetDateTime expiryTime = OffsetDateTime.now().plusMinutes(sasExpiryMinutes);

            BlobServiceSasSignatureValues sasValues = new BlobServiceSasSignatureValues(expiryTime, permission);
            String sasToken = blobClient.generateSas(sasValues);

            return blobClient.getBlobUrl() + "?" + sasToken;
        } catch (Exception ex) {
            log.error("Failed to generate SAS URL for blobPath: {}", blobPath, ex);
            throw new FileStorageException("Failed to generate secure file access URL", ex);
        }
    }

    public void deleteFileSafely(String blobPath) {
        if (blobPath == null || blobPath.isBlank()) {
            return;
        }

        BlobContainerClient containerClient = containerClientProvider.getIfAvailable();
        if (containerClient == null) {
            log.warn("Azure BlobContainerClient is not configured. Skipping delete for: {}", blobPath);
            return;
        }

        try {
            BlobClient blobClient = containerClient.getBlobClient(blobPath);
            boolean deleted = blobClient.deleteIfExists();
            if (deleted) {
                log.info("Successfully deleted blob from Azure Storage: {}", blobPath);
            } else {
                log.warn("Blob not found in Azure Storage during delete: {}", blobPath);
            }
        } catch (Exception ex) {
            log.error("Failed to delete blob '{}' from Azure Storage. Manual cleanup may be required.", blobPath, ex);
        }
    }

    private void validateFile(MultipartFile file, FileCategory category) {
        if (file == null || file.isEmpty()) {
            throw new BusinessValidationException("Uploaded file cannot be empty.");
        }

        String contentType = file.getContentType();
        if (contentType == null || !category.getAllowedContentTypes().contains(contentType)) {
            throw new BusinessValidationException(String.format(
                    "Invalid file type '%s' for %s. Allowed types: %s",
                    contentType, category.name(), category.getAllowedContentTypes()
            ));
        }
    }

    private BlobContainerClient getContainerClientOrThrow() {
        BlobContainerClient client = containerClientProvider.getIfAvailable();
        if (client == null) {
            throw new FileStorageException(
                    "Azure Blob Storage is not configured. Please set AZURE_STORAGE_CONNECTION_STRING.");
        }
        return client;
    }
}