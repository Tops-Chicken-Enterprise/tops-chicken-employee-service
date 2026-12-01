package com.topschicken.employeeservice.service.integration;

import com.azure.core.util.BinaryData;
import com.azure.core.util.Context;
import com.azure.storage.blob.BlobClient;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.models.BlobHttpHeaders;
import com.azure.storage.blob.options.BlobParallelUploadOptions;
import com.azure.storage.blob.sas.BlobSasPermission;
import com.azure.storage.blob.sas.BlobServiceSasSignatureValues;
import com.azure.storage.common.sas.SasProtocol;
import com.topschicken.employeeservice.dto.response.FileUploadResponseDto;
import com.topschicken.employeeservice.entity.enums.FileCategory;
import com.topschicken.employeeservice.exception.BusinessValidationException;
import com.topschicken.employeeservice.exception.FileStorageException;
import com.topschicken.employeeservice.exception.ResourceNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

@Slf4j
@Service
public class AzureBlobStorageService {

    private final ObjectProvider<BlobContainerClient> containerClientProvider;

    @Value("${azure.storage.sas-expiry-minutes:15}")
    private long sasExpiryMinutes;

    private static final Duration UPLOAD_TIMEOUT = Duration.ofSeconds(30);

    private static final Pattern VALID_BLOB_PATH_PATTERN = Pattern.compile(
            "^employees/[a-zA-Z0-9_-]+/(profile|documents|medical|vaccinations)/" +
                    "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\\.(jpg|png|webp|pdf)$"
    );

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

        String sanitizedEmpCode = (empCode != null) ? empCode.trim().replaceAll(
                "[^a-zA-Z0-9_-]", "") : "";
        if (sanitizedEmpCode.isEmpty()) {
            throw new BusinessValidationException("Invalid employee code for file storage path.");
        }

        String contentType = file.getContentType();
        String extension = CONTENT_TYPE_TO_EXT.getOrDefault(contentType, "bin");
        String blobPath = String.format("employees/%s/%s/%s.%s",
                sanitizedEmpCode, category.getFolderName(), UUID.randomUUID(), extension);

        try (InputStream inputStream = file.getInputStream()) {
            BlobClient blobClient = containerClient.getBlobClient(blobPath);
            BlobHttpHeaders headers = new BlobHttpHeaders().setContentType(contentType);

            BlobParallelUploadOptions options = new BlobParallelUploadOptions(
                    BinaryData.fromStream(inputStream, file.getSize())
            ).setHeaders(headers);

            blobClient.uploadWithResponse(options, UPLOAD_TIMEOUT, Context.NONE);
            log.info("Successfully uploaded file to Azure Blob Storage: {}", blobPath);

            String previewUrl = buildSasUrlForClient(blobClient);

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
        validateBlobPath(blobPath);
        BlobContainerClient containerClient = getContainerClientOrThrow();

        try {
            BlobClient blobClient = containerClient.getBlobClient(blobPath);
            if (!Boolean.TRUE.equals(blobClient.exists())) {
                throw new ResourceNotFoundException("Requested file does not exist in storage.");
            }
            return buildSasUrlForClient(blobClient);
        } catch (ResourceNotFoundException ex) {
            throw ex;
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

    private String buildSasUrlForClient(BlobClient blobClient) {
        OffsetDateTime nowUtc = OffsetDateTime.now(ZoneOffset.UTC);
        BlobSasPermission permission = new BlobSasPermission().setReadPermission(true);

        BlobServiceSasSignatureValues sasValues = new BlobServiceSasSignatureValues(
                nowUtc.plusMinutes(sasExpiryMinutes), permission
        )
                .setStartTime(nowUtc.minusMinutes(2))
                .setProtocol(SasProtocol.HTTPS_ONLY);

        String sasToken = blobClient.generateSas(sasValues);
        return blobClient.getBlobUrl() + "?" + sasToken;
    }

    private void validateBlobPath(String blobPath) {
        if (blobPath == null || !VALID_BLOB_PATH_PATTERN.matcher(blobPath).matches()) {
            throw new BusinessValidationException("Invalid or malformed blob path format.");
        }
    }

    private void validateFile(MultipartFile file, FileCategory category) {
        if (file == null || file.isEmpty()) {
            throw new BusinessValidationException("Uploaded file cannot be empty.");
        }

        if (file.getSize() > category.getMaxFileSizeBytes()) {
            long maxMb = category.getMaxFileSizeBytes() / (1024 * 1024);
            throw new BusinessValidationException(String.format(
                    "File size exceeds the maximum allowed limit of %dMB for %s.",
                    maxMb, category.name()
            ));
        }

        String contentType = file.getContentType();
        if (contentType == null || !category.getAllowedContentTypes().contains(contentType)) {
            throw new BusinessValidationException(String.format(
                    "Invalid file type '%s' for %s. Allowed types: %s",
                    contentType, category.name(), category.getAllowedContentTypes()
            ));
        }

        if (!matchesMagicBytes(file, contentType)) {
            throw new BusinessValidationException(
                    "File content does not match the declared file type (" + contentType + ")."
            );
        }
    }

    private boolean matchesMagicBytes(MultipartFile file, String contentType) {
        try (InputStream is = file.getInputStream()) {
            byte[] header = new byte[12];
            int bytesRead = is.read(header);
            if (bytesRead < 4) {
                return false;
            }

            return switch (contentType) {
                case "image/jpeg" -> (header[0] & 0xFF) == 0xFF
                        && (header[1] & 0xFF) == 0xD8
                        && (header[2] & 0xFF) == 0xFF;
                case "image/png" -> bytesRead >= 8
                        && (header[0] & 0xFF) == 0x89
                        && header[1] == 0x50
                        && header[2] == 0x4E
                        && header[3] == 0x47
                        && header[4] == 0x0D
                        && header[5] == 0x0A
                        && header[6] == 0x1A
                        && header[7] == 0x0A;
                case "image/webp" -> bytesRead >= 12
                        && header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F'
                        && header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P';
                case "application/pdf" -> bytesRead >= 5
                        && header[0] == '%' && header[1] == 'P' && header[2] == 'D'
                        && header[3] == 'F' && header[4] == '-';
                default -> false;
            };
        } catch (IOException ex) {
            throw new FileStorageException("Unable to inspect uploaded file header", ex);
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