package com.rc.controller;

import com.rc.common.Result;
import com.rc.service.FileStorage;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 图片上传。巡查照片、整改照片、随手拍都走这里。
 */
@RestController
@RequestMapping("/api/mp")
public class FileController {

    private final FileStorage fileStorage;

    public FileController(FileStorage fileStorage) {
        this.fileStorage = fileStorage;
    }

    @PostMapping("/files")
    @PreAuthorize("hasAuthority('file:upload')")
    public Result upload(@RequestParam("file") MultipartFile file) {
        String path = fileStorage.store(file);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("path", path);
        data.put("url", path);
        return Result.ok(data);
    }

    @DeleteMapping("/files")
    @PreAuthorize("hasAuthority('file:upload')")
    public Result delete(@RequestParam("path") String path) {
        fileStorage.delete(path);
        return Result.ok();
    }
}
