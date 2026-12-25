package com.rc.controller;

import com.rc.common.Result;
import com.rc.service.TroubleRecordService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * 隐患处理记录与台账统计。
 *
 * <p>对应参考系统的 {@code RsmHiddenTroubleRecordController}（原为骨架）；记录由 MVP
 * 的五态流程自动写入，这里提供时间线、分页查询与统计。</p>
 */
@RestController
@RequestMapping("/api/mp")
public class TroubleRecordController {

    private final TroubleRecordService troubleRecordService;

    public TroubleRecordController(TroubleRecordService troubleRecordService) {
        this.troubleRecordService = troubleRecordService;
    }

    /** 某个隐患的处理时间线。 */
    @GetMapping("/troubles/{id}/records")
    @PreAuthorize("hasAuthority('trouble:look')")
    public Result recordsOf(@PathVariable("id") Long id) {
        return troubleRecordService.recordsOf(id);
    }

    /** 处理记录分页查询。 */
    @GetMapping("/records")
    @PreAuthorize("hasAuthority('trouble:look')")
    public Result pageRecords(
            @RequestParam(value = "page_number", defaultValue = "1") long pageNumber,
            @RequestParam(value = "page_size", defaultValue = "10") long pageSize,
            @RequestParam(value = "action", required = false) String action,
            @RequestParam(value = "trouble_id", required = false) Long troubleId,
            @RequestParam(value = "operator_id", required = false) Long operatorId) {
        return troubleRecordService.pageRecords(pageNumber, pageSize, action, troubleId, operatorId);
    }

    /** 隐患台账统计（按创建时间区间，默认最近 30 天）。 */
    @GetMapping("/troubles/stats")
    @PreAuthorize("hasAuthority('trouble:look')")
    public Result stats(
            @RequestParam(value = "start_date", required = false)
            @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate startDate,
            @RequestParam(value = "end_date", required = false)
            @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate) {
        return troubleRecordService.stats(startDate, endDate);
    }
}
