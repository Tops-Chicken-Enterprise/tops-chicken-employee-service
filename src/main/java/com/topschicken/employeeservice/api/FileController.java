package com.topschicken.employeeservice.api;

import com.topschicken.employeeservice.dto.response.ApiResponseDto;
import com.topschicken.employeeservice.dto.response.FileUploadResponseDto;
import com.topschicken.employeeservice.entity.enums.FileCategory;
import com.topschicken.employeeservice.service.FileManagementService;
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

    private final FileManagementService fileManagementService;

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<FileUploadResponseDto>> uploadEmployeeFile(
            @RequestParam("employeeId") @Positive(message = "Employee ID must be positive") Long employeeId,
            @RequestParam("category") FileCategory category,
            @RequestParam("file") MultipartFile file) {

        log.info("REST request to upload {} file for employee ID: {}", category, employeeId);
        FileUploadResponseDto response = fileManagementService.uploadEmployeeFile(employeeId, category, file);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponseDto.success(HttpStatus.CREATED.value(),
                        "File uploaded successfully", response));
    }

    @GetMapping("/presigned-url")
    public ResponseEntity<ApiResponseDto<Map<String, String>>> getPresignedUrl(
            @RequestParam("blobPath") @NotBlank(message = "Blob path cannot be blank") String blobPath) {

        Map<String, String> response = fileManagementService.getPresignedUrl(blobPath);
        return ResponseEntity.ok(ApiResponseDto.success(HttpStatus.OK.value(),
                "Presigned URL generated successfully", response));
    }
}