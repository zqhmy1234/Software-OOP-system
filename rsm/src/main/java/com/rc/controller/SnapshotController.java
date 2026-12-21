package com.rc.controller;

import com.rc.common.Result;
import com.rc.domain.dto.SnapshotSubmitForm;
import com.rc.service.SnapshotService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 随手拍上报与审核池。
 */
@RestController
@RequestMapping("/api/mp")
public class SnapshotController {

    private final SnapshotService snapshotService;

    public SnapshotController(SnapshotService snapshotService) {
        this.snapshotService = snapshotService;
    }

    @GetMapping("/snapshots")
    @PreAuthorize("hasAuthority('snapshot:look')")
    public Result list(@RequestParam(value = "page_number", defaultValue = "1") long pageNumber,
                       @RequestParam(value = "page_size", defaultValue = "10") long pageSize,
                       @RequestParam(value = "status", required = false) Integer status) {
        return snapshotService.page(pageNumber, pageSize, status);
    }

    @GetMapping("/snapshots/{id}")
    @PreAuthorize("hasAuthority('snapshot:look')")
    public Result detail(@PathVariable("id") Long id) {
        return snapshotService.detail(id);
    }

    @PostMapping("/snapshots")
    @PreAuthorize("hasAuthority('snapshot:add')")
    public Result submit(@RequestBody SnapshotSubmitForm form) {
        return snapshotService.submit(form);
    }

    @PostMapping("/snapshots/{id}/review")
    @PreAuthorize("hasAuthority('snapshot:audit')")
    public Result review(@PathVariable("id") Long id, @RequestBody(required = false) Map<String, Object> body) {
        boolean asTrouble = body != null && Boolean.TRUE.equals(body.get("asTrouble"));
        String reply = body == null ? null : (String) body.get("reply");
        return snapshotService.review(id, asTrouble, reply);
    }
}
