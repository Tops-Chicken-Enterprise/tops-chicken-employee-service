package com.topschicken.employeeservice.service;

import com.topschicken.employeeservice.dto.response.FileUploadResponseDto;
import com.topschicken.employeeservice.entity.enums.FileCategory;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

public interface FileManagementService {

    FileUploadResponseDto uploadEmployeeFile(Long employeeId, FileCategory category, MultipartFile file);

    Map<String, String> getPresignedUrl(String blobPath);
}