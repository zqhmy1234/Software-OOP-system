package com.rc.controller;

import com.rc.common.Result;
import com.rc.service.TaskExcelService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

/**
 * 作业计划 Excel 批量导入 / 导出 / 模板。
 */
@RestController
@RequestMapping("/api/mp")
public class TaskExcelController {

    private static final MediaType XLSX = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final TaskExcelService taskExcelService;

    public TaskExcelController(TaskExcelService taskExcelService) {
        this.taskExcelService = taskExcelService;
    }

    /** 批量导入作业（xlsx / xls）。逐行返回结果。 */
    @PostMapping("/tasks/import")
    @PreAuthorize("hasAuthority('task:add')")
    public Result importTasks(@RequestParam("file") MultipartFile file) {
        return taskExcelService.importTasks(file);
    }

    /** 下载导入模板。 */
    @GetMapping("/tasks/import/template")
    @PreAuthorize("hasAuthority('task:add')")
    public ResponseEntity<byte[]> template() {
        return xlsx(taskExcelService.template(), "作业导入模板.xlsx");
    }

    /** 按作业日 / 审批状态导出作业列表。 */
    @GetMapping("/tasks/export")
    @PreAuthorize("hasAuthority('task:look')")
    public ResponseEntity<byte[]> export(
            @RequestParam(value = "task_date", required = false)
            @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate taskDate,
            @RequestParam(value = "approval_status", required = false) Integer approvalStatus) {
        return xlsx(taskExcelService.exportTasks(taskDate, approvalStatus), "作业列表.xlsx");
    }

    private ResponseEntity<byte[]> xlsx(byte[] bytes, String filename) {
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(filename, StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(XLSX)
                .body(bytes);
    }
}
