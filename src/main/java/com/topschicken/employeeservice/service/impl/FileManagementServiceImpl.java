package com.topschicken.employeeservice.service.impl;

import com.topschicken.employeeservice.dto.response.FileUploadResponseDto;
import com.topschicken.employeeservice.entity.Employee;
import com.topschicken.employeeservice.entity.enums.FileCategory;
import com.topschicken.employeeservice.exception.BusinessValidationException;
import com.topschicken.employeeservice.exception.ResourceNotFoundException;
import com.topschicken.employeeservice.repository.EmployeeRepository;
import com.topschicken.employeeservice.service.FileManagementService;
import com.topschicken.employeeservice.service.integration.AzureBlobStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FileManagementServiceImpl implements FileManagementService {

    private final AzureBlobStorageService azureBlobStorageService;
    private final EmployeeRepository employeeRepository;

    @Override
    public FileUploadResponseDto uploadEmployeeFile(Long employeeId, FileCategory category, MultipartFile file) {
        if (category == FileCategory.PROFILE_IMAGE) {
            throw new BusinessValidationException(
                    "Use POST /api/v1/employee/{id}/profile-image to upload profile images.");
        }

        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with ID: " + employeeId));

        return azureBlobStorageService.uploadFile(file, employee.getEmpCode(), category);
    }

    @Override
    public Map<String, String> getPresignedUrl(String blobPath) {
        String sasUrl = azureBlobStorageService.generateReadOnlySasUrl(blobPath);
        return Map.of(
                "blobPath", blobPath,
                "url", sasUrl
        );
    }
}