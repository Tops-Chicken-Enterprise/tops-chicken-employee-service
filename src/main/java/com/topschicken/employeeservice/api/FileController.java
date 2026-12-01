package com.topschicken.employeeservice.api;

import com.topschicken.employeeservice.dto.response.ApiResponseDto;
import com.topschicken.employeeservice.dto.response.FileUploadResponseDto;
import com.topschicken.employeeservice.entity.Employee;
import com.topschicken.employeeservice.entity.enums.FileCategory;
import com.topschicken.employeeservice.exception.BusinessValidationException;
import com.topschicken.employeeservice.exception.ResourceNotFoundException;
import com.topschicken.employeeservice.repository.EmployeeRepository;
import com.topschicken.employeeservice.service.integration.AzureBlobStorageService;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@Slf4j
@Validated
@RestController
@RequestMapping("/files")
@RequiredArgsConstructor
public class FileController {

    private final AzureBlobStorageService azureBlobStorageService;
    private final EmployeeRepository employeeRepository;

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<FileUploadResponseDto>> uploadEmployeeFile(
            @RequestParam("employeeId") @Positive(message = "Employee ID must be positive") Long employeeId,
            @RequestParam("category") FileCategory category,
            @RequestParam("file") MultipartFile file) {

        if (category == FileCategory.PROFILE_IMAGE) {
            throw new BusinessValidationException(
                    "Use POST /api/v1/employee/{id}/profile-image to upload profile images.");
        }

        log.info("REST request to upload {} file for employee ID: {}", category, employeeId);

        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with ID: " + employeeId));

        FileUploadResponseDto response = azureBlobStorageService.uploadFile(file, employee.getEmpCode(), category);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponseDto.success(HttpStatus.CREATED.value(),
                        "File uploaded successfully", response));
    }

    @GetMapping("/presigned-url")
    public ResponseEntity<ApiResponseDto> getPresignedUrl(
            @RequestParam("blobPath") @NotBlank(message = "Blob path cannot be blank") String blobPath) {

        if (blobPath.contains("..")) {
            throw new BusinessValidationException("Invalid blob path.");
        }

        String sasUrl = azureBlobStorageService.generateReadOnlySasUrl(blobPath);
        return ResponseEntity.ok(ApiResponseDto.success(HttpStatus.OK.value(),
                "Presigned URL generated successfully", Map.of(
                        "blobPath", blobPath,
                        "url", sasUrl
                )));
    }

}