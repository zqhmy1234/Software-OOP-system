package com.rc.controller;

import com.rc.common.Result;
import com.rc.domain.entity.RsmPatrolPoint;
import com.rc.service.PatrolPointService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 巡查点接口。扫码入口 {@code /patrol/scan?code=...} 也在这里。
 */
@RestController
@RequestMapping("/api/mp")
public class PatrolPointController {

    private final PatrolPointService pointService;

    public PatrolPointController(PatrolPointService pointService) {
        this.pointService = pointService;
    }

    @GetMapping("/patrol/points")
    @PreAuthorize("hasAuthority('point:look')")
    public Result list(@RequestParam(value = "page_number", defaultValue = "1") long pageNumber,
                       @RequestParam(value = "page_size", defaultValue = "10") long pageSize,
                       @RequestParam(value = "risk_id", required = false) Long riskId) {
        return pointService.page(pageNumber, pageSize, riskId);
    }

    @GetMapping("/patrol/points/{id}")
    @PreAuthorize("hasAuthority('point:look')")
    public Result detail(@PathVariable("id") Long id) {
        return pointService.detail(id);
    }

    @PostMapping("/patrol/points")
    @PreAuthorize("hasAuthority('point:edit')")
    public Result create(@RequestBody RsmPatrolPoint point) {
        return pointService.create(point);
    }

    @PutMapping("/patrol/points/{id}")
    @PreAuthorize("hasAuthority('point:edit')")
    public Result update(@PathVariable("id") Long id, @RequestBody RsmPatrolPoint point) {
        return pointService.update(id, point);
    }

    @DeleteMapping("/patrol/points/{id}")
    @PreAuthorize("hasAuthority('point:edit')")
    public Result delete(@PathVariable("id") Long id) {
        return pointService.delete(id);
    }
}
