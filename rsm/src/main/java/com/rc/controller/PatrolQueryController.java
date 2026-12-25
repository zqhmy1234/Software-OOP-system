package com.rc.controller;

import com.rc.common.Result;
import com.rc.service.PatrolQueryService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * 巡查查询：待查项、巡查统计、按日期区间查巡查记录。
 *
 * <p>与 MVP 的 {@code PatrolController} 互补：那边面向"现场执行"（今日/扫码/提交），
 * 这边面向"管理查询"（待查项跟踪、完成率统计、按日期区间查台账）。</p>
 */
@RestController
@RequestMapping("/api/mp/patrol")
public class PatrolQueryController {

    private final PatrolQueryService patrolQueryService;

    public PatrolQueryController(PatrolQueryService patrolQueryService) {
        this.patrolQueryService = patrolQueryService;
    }

    /** 巡查统计（默认最近 7 天）。 */
    @GetMapping("/stats")
    @PreAuthorize("hasAuthority('patrol:patrolRecord:look')")
    public Result stats(
            @RequestParam(value = "start_date", required = false)
            @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate startDate,
            @RequestParam(value = "end_date", required = false)
            @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate) {
        return patrolQueryService.stats(startDate, endDate);
    }

    /** 按日期区间分页查巡查清单。 */
    @GetMapping("/records")
    @PreAuthorize("hasAuthority('patrol:patrolRecord:look')")
    public Result records(
            @RequestParam(value = "page_number", defaultValue = "1") long pageNumber,
            @RequestParam(value = "page_size", defaultValue = "10") long pageSize,
            @RequestParam(value = "start_date", required = false)
            @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate startDate,
            @RequestParam(value = "end_date", required = false)
            @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate,
            @RequestParam(value = "status", required = false) Integer status) {
        return patrolQueryService.records(pageNumber, pageSize, startDate, endDate, status);
    }

    /** 待查项分页：可按清单、作业、点位、实时状态、关键字筛选。 */
    @GetMapping("/unverified-risks")
    @PreAuthorize("hasAuthority('patrol:patrolRecord:look')")
    public Result unverifiedRisks(
            @RequestParam(value = "page_number", defaultValue = "1") long pageNumber,
            @RequestParam(value = "page_size", defaultValue = "10") long pageSize,
            @RequestParam(value = "checklist_id", required = false) Long checklistId,
            @RequestParam(value = "task_id", required = false) Long taskId,
            @RequestParam(value = "point_id", required = false) Long pointId,
            @RequestParam(value = "status", required = false) Integer status,
            @RequestParam(value = "keyword", required = false) String keyword) {
        return patrolQueryService.pageUnverifiedRisks(pageNumber, pageSize, checklistId, taskId,
                pointId, status, keyword);
    }

    /** 待查项详情。 */
    @GetMapping("/unverified-risks/{id}")
    @PreAuthorize("hasAuthority('patrol:patrolRecord:look')")
    public Result unverifiedRiskDetail(@PathVariable("id") Long id) {
        return patrolQueryService.unverifiedRiskDetail(id);
    }
}
