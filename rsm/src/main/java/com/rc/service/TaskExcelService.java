package com.rc.service;

import com.rc.common.Result;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;

/**
 * 作业计划 Excel 批量导入 / 导出。
 */
public interface TaskExcelService {

    /**
     * 导入作业：逐行校验并走 {@link TaskService#create} 的同一套规则
     * （必须关联风险库风险；A 级待审批，B/C/D 自动通过并生成清单）。
     * 返回逐行结果，不会因为某一行失败而整体失败。
     */
    Result importTasks(MultipartFile file);

    /** 按作业日 / 审批状态导出作业列表（xlsx）。 */
    byte[] exportTasks(LocalDate taskDate, Integer approvalStatus);

    /** 导入模板（xlsx，含表头与示例行）。 */
    byte[] template();
}
