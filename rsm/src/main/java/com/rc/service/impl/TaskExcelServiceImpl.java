package com.rc.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.rc.common.BusinessException;
import com.rc.common.Result;
import com.rc.domain.dto.TaskImportResult;
import com.rc.domain.entity.RsmTask;
import com.rc.mapper.RsmTaskMapper;
import com.rc.service.TaskExcelService;
import com.rc.service.TaskService;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

/**
 * 作业计划 Excel 导入/导出实现。
 *
 * <p>导入逐行调用 {@link TaskService#create}，与手工新建共用同一套业务规则；
 * 某一行的异常被捕获并记录下来，不影响其余行，最后统一返回成功/失败统计。</p>
 */
@Slf4j
@Service
public class TaskExcelServiceImpl implements TaskExcelService {

    /** 模板/导出/导入共用的列顺序。 */
    private static final String[] HEADERS = {
            "作业名称", "类型名称", "班组名称", "开始时间", "结束时间",
            "作业日", "风险ID", "负责人", "作业描述", "作业位置"
    };
    private static final String[] EXAMPLE_ROW = {
            "示例-主井提升作业", "日常生产", "提升班", "2026-12-01 08:00:00", "2026-12-01 17:00:00",
            "2026-12-01", "1", "张三", "示例行，导入前请删除", "主井井口"
    };

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATE_TIME_MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter[] DATE_TIME_FORMATS = {
            DATE_TIME, DATE_TIME_MINUTE,
            DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm")
    };
    private static final DateTimeFormatter[] DATE_FORMATS = {
            DATE,
            DateTimeFormatter.ofPattern("yyyy/MM/dd")
    };
    private final RsmTaskMapper taskMapper;
    private final TaskService taskService;
    private final DataFormatter formatter = new DataFormatter(Locale.CHINA);

    public TaskExcelServiceImpl(RsmTaskMapper taskMapper, TaskService taskService) {
        this.taskMapper = taskMapper;
        this.taskService = taskService;
    }

    /* ---------------- 导入 ---------------- */

    @Override
    public Result importTasks(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw BusinessException.badRequest("请选择要导入的 Excel 文件");
        }
        TaskImportResult result = new TaskImportResult();
        try (InputStream in = file.getInputStream(); Workbook workbook = WorkbookFactory.create(in)) {
            Sheet sheet = workbook.getSheetAt(0);
            if (sheet == null) {
                throw BusinessException.badRequest("Excel 中没有工作表");
            }
            for (int r = 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null || isBlankRow(row)) {
                    continue;
                }
                try {
                    RsmTask task = readRow(row);
                    taskService.create(task);
                    result.setSuccessCount(result.getSuccessCount() + 1);
                } catch (BusinessException e) {
                    result.setFailCount(result.getFailCount() + 1);
                    result.getErrors().add(new TaskImportResult.RowError(r + 1, e.getMessage()));
                } catch (Exception e) {
                    log.warn("导入作业第 {} 行失败", r + 1, e);
                    result.setFailCount(result.getFailCount() + 1);
                    result.getErrors().add(new TaskImportResult.RowError(r + 1, "数据格式错误：" + e.getMessage()));
                }
            }
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw BusinessException.badRequest("Excel 文件解析失败：" + e.getMessage());
        }
        return Result.ok("导入完成：成功 " + result.getSuccessCount() + " 条，失败 " + result.getFailCount() + " 条", result);
    }

    private boolean isBlankRow(Row row) {
        for (int c = 0; c < HEADERS.length; c++) {
            if (StrUtil.isNotBlank(text(row, c))) {
                return false;
            }
        }
        return true;
    }

    private RsmTask readRow(Row row) {
        RsmTask task = new RsmTask();
        task.setTaskName(text(row, 0));
        task.setTypeName(emptyToNull(text(row, 1)));
        task.setDeptName(emptyToNull(text(row, 2)));
        task.setStartTime(dateTime(row, 3));
        task.setEndTime(dateTime(row, 4));
        task.setTaskDate(date(row, 5));
        task.setRiskId(number(row, 6));
        task.setMandateHolder(emptyToNull(text(row, 7)));
        task.setTaskDesc(emptyToNull(text(row, 8)));
        task.setPositionInfo(emptyToNull(text(row, 9)));
        return task;
    }

    /* ---------------- 导出 ---------------- */

    @Override
    public byte[] exportTasks(LocalDate taskDate, Integer approvalStatus) {
        List<RsmTask> tasks = taskMapper.selectList(new LambdaQueryWrapper<RsmTask>()
                .eq(taskDate != null, RsmTask::getTaskDate, taskDate)
                .eq(approvalStatus != null, RsmTask::getApprovalStatus, approvalStatus)
                .orderByDesc(RsmTask::getId));
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("作业列表");
            writeHeader(workbook, sheet);
            int r = 1;
            for (RsmTask t : tasks) {
                Row row = sheet.createRow(r++);
                row.createCell(0).setCellValue(nvl(t.getTaskName()));
                row.createCell(1).setCellValue(nvl(t.getTypeName()));
                row.createCell(2).setCellValue(nvl(t.getDeptName()));
                row.createCell(3).setCellValue(fmt(t.getStartTime()));
                row.createCell(4).setCellValue(fmt(t.getEndTime()));
                row.createCell(5).setCellValue(t.getTaskDate() == null ? "" : t.getTaskDate().format(DATE));
                row.createCell(6).setCellValue(t.getRiskId() == null ? "" : String.valueOf(t.getRiskId()));
                row.createCell(7).setCellValue(nvl(t.getMandateHolder()));
                row.createCell(8).setCellValue(nvl(t.getTaskDesc()));
                row.createCell(9).setCellValue(nvl(t.getPositionInfo()));
            }
            for (int c = 0; c < HEADERS.length; c++) {
                sheet.setColumnWidth(c, 20 * 256);
            }
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("导出作业失败", e);
        }
    }

    @Override
    public byte[] template() {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("作业导入");
            writeHeader(workbook, sheet);
            Row example = sheet.createRow(1);
            for (int c = 0; c < EXAMPLE_ROW.length; c++) {
                example.createCell(c).setCellValue(EXAMPLE_ROW[c]);
            }
            for (int c = 0; c < HEADERS.length; c++) {
                sheet.setColumnWidth(c, 20 * 256);
            }

            Sheet guide = workbook.createSheet("填写说明");
            String[] lines = {
                    "1. 第一行表头不要修改，从第二行开始填写；示例行请删除或覆盖。",
                    "2. 作业名称、风险ID 必填；风险ID 必须存在于风险库（rsm_risk.id）。",
                    "3. 开始时间/结束时间格式：yyyy-MM-dd HH:mm:ss；作业日格式：yyyy-MM-dd，留空则取当天。",
                    "4. 风险等级由关联风险自动带出：A 级进入待审批，B/C/D 级自动通过并生成巡查清单。",
                    "5. 导入结果会逐行返回：成功的行已创建，失败的行在 errors 里标明行号与原因。"
            };
            for (int i = 0; i < lines.length; i++) {
                guide.createRow(i).createCell(0).setCellValue(lines[i]);
            }
            guide.setColumnWidth(0, 100 * 256);
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("生成导入模板失败", e);
        }
    }

    /* ---------------- 单元格读取 ---------------- */

    private void writeHeader(Workbook workbook, Sheet sheet) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(true);
        style.setFont(font);
        Row header = sheet.createRow(0);
        for (int c = 0; c < HEADERS.length; c++) {
            Cell cell = header.createCell(c);
            cell.setCellValue(HEADERS[c]);
            cell.setCellStyle(style);
        }
    }

    private String text(Row row, int col) {
        Cell cell = row.getCell(col);
        if (cell == null) {
            return "";
        }
        return StrUtil.trimToEmpty(formatter.formatCellValue(cell));
    }

    private LocalDateTime dateTime(Row row, int col) {
        Cell cell = row.getCell(col);
        if (cell == null) {
            return null;
        }
        if (cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
            return cell.getLocalDateTimeCellValue();
        }
        String raw = text(row, col);
        if (StrUtil.isBlank(raw)) {
            return null;
        }
        for (DateTimeFormatter f : DATE_TIME_FORMATS) {
            try {
                return LocalDateTime.parse(raw, f);
            } catch (DateTimeParseException ignored) {
                // try next
            }
        }
        // 只写日期：按当天 00:00:00 处理
        LocalDate d = parseDate(raw);
        if (d != null) {
            return d.atStartOfDay();
        }
        throw BusinessException.badRequest("时间格式错误（应为 yyyy-MM-dd HH:mm:ss）：" + raw);
    }

    private LocalDate date(Row row, int col) {
        Cell cell = row.getCell(col);
        if (cell == null) {
            return null;
        }
        if (cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
            return cell.getLocalDateTimeCellValue().toLocalDate();
        }
        String raw = text(row, col);
        if (StrUtil.isBlank(raw)) {
            return null;
        }
        LocalDate d = parseDate(raw);
        if (d == null) {
            throw BusinessException.badRequest("日期格式错误（应为 yyyy-MM-dd）：" + raw);
        }
        return d;
    }

    private LocalDate parseDate(String raw) {
        for (DateTimeFormatter f : DATE_FORMATS) {
            try {
                return LocalDate.parse(raw, f);
            } catch (DateTimeParseException ignored) {
                // try next
            }
        }
        return null;
    }

    private Long number(Row row, int col) {
        Cell cell = row.getCell(col);
        if (cell == null) {
            return null;
        }
        if (cell.getCellType() == CellType.NUMERIC) {
            return (long) cell.getNumericCellValue();
        }
        String raw = text(row, col);
        if (StrUtil.isBlank(raw)) {
            return null;
        }
        try {
            return Long.parseLong(raw.replace(".0", ""));
        } catch (NumberFormatException e) {
            throw BusinessException.badRequest("风险ID 必须是数字：" + raw);
        }
    }

    private String emptyToNull(String s) {
        return StrUtil.isBlank(s) ? null : s;
    }

    private String nvl(String s) {
        return s == null ? "" : s;
    }

    private String fmt(LocalDateTime t) {
        return t == null ? "" : t.format(DATE_TIME);
    }
}
