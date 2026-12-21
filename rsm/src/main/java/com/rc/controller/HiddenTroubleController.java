package com.rc.controller;

import com.rc.common.Result;
import com.rc.service.HiddenTroubleService;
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
import java.util.Map;

/**
 * 隐患台账与五态闭环。
 */
@RestController
@RequestMapping("/api/mp")
public class HiddenTroubleController {

    private final HiddenTroubleService troubleService;

    public HiddenTroubleController(HiddenTroubleService troubleService) {
        this.troubleService = troubleService;
    }

    @GetMapping("/troubles")
    @PreAuthorize("hasAuthority('trouble:look')")
    public Result list(@RequestParam(value = "page_number", defaultValue = "1") long pageNumber,
                       @RequestParam(value = "page_size", defaultValue = "10") long pageSize,
                       @RequestParam(value = "status", required = false) Integer status,
                       @RequestParam(value = "source", required = false) Integer source,
                       @RequestParam(value = "overdue", required = false) Boolean overdue,
                       @RequestParam(value = "keyword", required = false) String keyword,
                       @RequestParam(value = "today", required = false)
                       @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate today) {
        return troubleService.page(pageNumber, pageSize, status, source, overdue, keyword,
                today == null ? LocalDate.now() : today);
    }

    /** 我负责整改的隐患。路径沿用参考系统的 /me/xxx 风格。 */
    @GetMapping("/me/troubles")
    @PreAuthorize("hasAuthority('trouble:look')")
    public Result mine() {
        return troubleService.mine();
    }

    @GetMapping("/troubles/{id}")
    @PreAuthorize("hasAuthority('trouble:look')")
    public Result detail(@PathVariable("id") Long id) {
        return troubleService.detail(id);
    }

    @PostMapping("/troubles/{id}/audit")
    @PreAuthorize("hasAuthority('trouble:audit')")
    public Result audit(@PathVariable("id") Long id, @RequestBody(required = false) Map<String, Object> body) {
        boolean asTrouble = body == null || !Boolean.FALSE.equals(body.get("asTrouble"));
        String opinion = body == null ? null : (String) body.get("opinion");
        return troubleService.audit(id, asTrouble, opinion);
    }

    @PostMapping("/troubles/{id}/assign")
    @PreAuthorize("hasAuthority('trouble:assign')")
    public Result assign(@PathVariable("id") Long id, @RequestBody Map<String, Object> body) {
        Object handlerId = body.get("handlerId");
        if (handlerId == null) {
            throw com.rc.common.BusinessException.badRequest("请选择整改人");
        }
        Object deadlineDays = body.get("deadlineDays");
        String opinion = (String) body.get("opinion");
        return troubleService.assign(id,
                Long.valueOf(handlerId.toString()),
                deadlineDays == null ? null : Integer.valueOf(deadlineDays.toString()),
                opinion);
    }

    @PostMapping("/troubles/{id}/rectify")
    @PreAuthorize("hasAuthority('trouble:rectify')")
    public Result rectify(@PathVariable("id") Long id, @RequestBody(required = false) Map<String, String> body) {
        String desc = body == null ? null : body.get("desc");
        String imgPath = body == null ? null : body.get("imgPath");
        return troubleService.rectify(id, desc, imgPath);
    }

    @PostMapping("/troubles/{id}/review")
    @PreAuthorize("hasAuthority('trouble:review')")
    public Result review(@PathVariable("id") Long id, @RequestBody(required = false) Map<String, Object> body) {
        boolean pass = body == null || !Boolean.FALSE.equals(body.get("pass"));
        String opinion = body == null ? null : (String) body.get("opinion");
        return troubleService.review(id, pass, opinion);
    }
}
