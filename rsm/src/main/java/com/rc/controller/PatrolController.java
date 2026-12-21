package com.rc.controller;

import com.rc.common.Result;
import com.rc.domain.dto.ItemSubmitForm;
import com.rc.service.PatrolItemService;
import com.rc.service.PatrolService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * 巡查清单与巡检项。路径沿用参考系统的 {@code /api/mp/patrol/**} 风格。
 */
@RestController
@RequestMapping("/api/mp")
public class PatrolController {

    private final PatrolService patrolService;
    private final PatrolItemService itemService;

    public PatrolController(PatrolService patrolService, PatrolItemService itemService) {
        this.patrolService = patrolService;
        this.itemService = itemService;
    }

    @GetMapping("/patrol/checklists")
    @PreAuthorize("hasAuthority('patrol:patrolRecord:look')")
    public Result lists(@RequestParam(value = "page_number", defaultValue = "1") long pageNumber,
                        @RequestParam(value = "page_size", defaultValue = "10") long pageSize,
                        @RequestParam(value = "list_date", required = false)
                        @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate listDate,
                        @RequestParam(value = "status", required = false) Integer status) {
        return patrolService.pageLists(pageNumber, pageSize, listDate, status);
    }

    @GetMapping("/patrol/today")
    @PreAuthorize("hasAuthority('patrol:patrolRecord:look')")
    public Result today() {
        return patrolService.todayLists();
    }

    @GetMapping("/patrol/checklists/{id}")
    @PreAuthorize("hasAuthority('patrol:patrolRecord:look')")
    public Result detail(@PathVariable("id") Long id) {
        return patrolService.listDetail(id);
    }

    @GetMapping("/patrol/scan")
    @PreAuthorize("hasAuthority('patrol:patrolRecord:look')")
    public Result scan(@RequestParam("code") String code) {
        return patrolService.scan(code);
    }

    @PostMapping("/patrol/items/{id}/submit")
    @PreAuthorize("hasAuthority('patrol:patrolRecord:record')")
    public Result submit(@PathVariable("id") Long id, @RequestBody ItemSubmitForm form) {
        return itemService.submit(id, form);
    }

    @PostMapping("/patrol/items/sync")
    @PreAuthorize("hasAuthority('patrol:patrolRecord:record')")
    public Result sync(@RequestBody List<ItemSubmitForm> forms) {
        return itemService.sync(forms);
    }
}
