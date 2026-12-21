package com.rc.controller;

import com.rc.common.Result;
import com.rc.service.DashboardService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 今日看板。
 */
@RestController
@RequestMapping("/api/mp")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/dashboard/today")
    @PreAuthorize("hasAuthority('dashboard:look')")
    public Result today() {
        return dashboardService.today();
    }
}
