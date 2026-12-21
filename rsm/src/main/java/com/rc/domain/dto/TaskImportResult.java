package com.rc.domain.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 作业 Excel 批量导入结果：逐行反馈成功/失败原因（参考系统的异步写库没有反馈，这里同步执行）。
 */
@Data
public class TaskImportResult {

    private int successCount;
    private int failCount;
    private List<RowError> errors = new ArrayList<>();

    /** 出错的行（从 1 开始的 Excel 行号）与原因。 */
    @Data
    @AllArgsConstructor
    public static class RowError {
        private int row;
        private String message;
    }
}
