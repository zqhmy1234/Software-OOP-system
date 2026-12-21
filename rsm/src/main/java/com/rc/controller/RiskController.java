package com.rc.controller;

import com.rc.common.Result;
import com.rc.domain.entity.RsmRisk;
import com.rc.service.RiskService;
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
 * 风险库接口。
 */
@RestController
@RequestMapping("/api/mp")
public class RiskController {

    private final RiskService riskService;

    public RiskController(RiskService riskService) {
        this.riskService = riskService;
    }

    @GetMapping("/risks")
    @PreAuthorize("hasAuthority('risk:look')")
    public Result list(@RequestParam(value = "page_number", defaultValue = "1") long pageNumber,
                       @RequestParam(value = "page_size", defaultValue = "10") long pageSize,
                       @RequestParam(value = "keyword", required = false) String keyword,
                       @RequestParam(value = "risk_level", required = false) String riskLevel) {
        return riskService.page(pageNumber, pageSize, keyword, riskLevel);
    }

    @GetMapping("/risks/all")
    @PreAuthorize("hasAuthority('risk:look')")
    public Result listAll() {
        return riskService.listAll();
    }

    @GetMapping("/risks/{id}")
    @PreAuthorize("hasAuthority('risk:look')")
    public Result detail(@PathVariable("id") Long id) {
        return riskService.detail(id);
    }

    @PostMapping("/risks")
    @PreAuthorize("hasAuthority('risk:edit')")
    public Result create(@RequestBody RsmRisk risk) {
        return riskService.create(risk);
    }

    @PutMapping("/risks/{id}")
    @PreAuthorize("hasAuthority('risk:edit')")
    public Result update(@PathVariable("id") Long id, @RequestBody RsmRisk risk) {
        return riskService.update(id, risk);
    }

    @DeleteMapping("/risks/{id}")
    @PreAuthorize("hasAuthority('risk:edit')")
    public Result delete(@PathVariable("id") Long id) {
        return riskService.delete(id);
    }
}
