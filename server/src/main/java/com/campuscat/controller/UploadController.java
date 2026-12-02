package com.campuscat.controller;

import com.campuscat.common.Result;
import com.campuscat.service.UploadService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

/**
 * 通用上传接口
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class UploadController {

    private final UploadService uploadService;

    /** 图片上传：multipart 表单字段名 file，返回 {url, thumbUrl} */
    @PostMapping("/upload")
    public Result<Map<String, String>> upload(@RequestParam("file") MultipartFile file) {
        return Result.ok(uploadService.upload(file));
    }
}
