package com.rc.controller;

import com.rc.common.Result;
import com.rc.domain.entity.RsmTask;
import com.rc.service.TaskService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Map;

/**
 * 作业计划与 A 级审批。
 */
@RestController
@RequestMapping("/api/mp")
public class TaskController {

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @GetMapping("/tasks")
    @PreAuthorize("hasAuthority('task:look')")
    public Result list(@RequestParam(value = "page_number", defaultValue = "1") long pageNumber,
                       @RequestParam(value = "page_size", defaultValue = "10") long pageSize,
                       @RequestParam(value = "task_date", required = false)
                       @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate taskDate,
                       @RequestParam(value = "approval_status", required = false) Integer approvalStatus) {
        return taskService.page(pageNumber, pageSize, taskDate, approvalStatus);
    }

    @GetMapping("/tasks/{id}")
    @PreAuthorize("hasAuthority('task:look')")
    public Result detail(@PathVariable("id") Long id) {
        return taskService.detail(id);
    }

    @PostMapping("/tasks")
    @PreAuthorize("hasAuthority('task:add')")
    public Result create(@RequestBody RsmTask task) {
        return taskService.create(task);
    }

    @PutMapping("/tasks/{id}")
    @PreAuthorize("hasAnyAuthority('task:add','task:audit')")
    public Result update(@PathVariable("id") Long id, @RequestBody RsmTask task) {
        return taskService.update(id, task);
    }

    @PostMapping("/tasks/{id}/approve")
    @PreAuthorize("hasAuthority('task:audit')")
    public Result approve(@PathVariable("id") Long id, @RequestBody(required = false) Map<String, String> body) {
        return taskService.approve(id, body == null ? null : body.get("opinion"));
    }

    @PostMapping("/tasks/{id}/reject")
    @PreAuthorize("hasAuthority('task:audit')")
    public Result reject(@PathVariable("id") Long id, @RequestBody(required = false) Map<String, String> body) {
        return taskService.reject(id, body == null ? null : body.get("opinion"));
    }

    @PostMapping("/tasks/{id}/generate")
    @PreAuthorize("hasAnyAuthority('task:audit','task:add')")
    public Result regenerate(@PathVariable("id") Long id) {
        return taskService.regenerate(id);
    }
}
