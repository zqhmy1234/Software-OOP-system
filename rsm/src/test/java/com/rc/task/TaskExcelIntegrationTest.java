package com.rc.task;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * 同学c 模块：作业计划与风险管理 —— Excel 批量导入导出、模板、删除作业。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql(scripts = "/db/reset.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
class TaskExcelIntegrationTest {

    private static final String[] HEADERS = {
            "作业名称", "类型名称", "班组名称", "开始时间", "结束时间",
            "作业日", "风险ID", "负责人", "作业描述", "作业位置"
    };

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private final Map<String, String> tokens = new HashMap<>();

    private String token(String user) throws Exception {
        String cached = tokens.get(user);
        if (cached != null) {
            return cached;
        }
        MvcResult result = mockMvc.perform(post("/api/mp/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("username", user, "password", "123456"))))
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        String t = body.get("data").get("token").asText();
        tokens.put(user, t);
        return t;
    }

    @Test
    @DisplayName("导入模板可下载；导入逐行返回结果：A 级待审批、B 级自动通过并生成清单、坏行给出原因")
    void importWorkbookRowByRow() throws Exception {
        String safety = token("safety");

        // 模板
        MvcResult tpl = mockMvc.perform(get("/api/mp/tasks/import/template").header("authorization", safety))
                .andReturn();
        assertThat(tpl.getResponse().getStatus()).isEqualTo(200);
        byte[] tplBytes = tpl.getResponse().getContentAsByteArray();
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(tplBytes))) {
            Row header = wb.getSheetAt(0).getRow(0);
            for (int c = 0; c < HEADERS.length; c++) {
                assertThat(header.getCell(c).getStringCellValue()).isEqualTo(HEADERS[c]);
            }
        }

        // 组一份导入文件：第 2 行 A 级；第 3 行 B 级；第 4 行风险不存在
        byte[] xlsx = buildWorkbook(
                new String[]{"导入-A级提升", "日常生产", "提升班", "2026-12-01 08:00:00", "2026-12-01 17:00:00",
                        "2026-12-01", "1", "张三", "A 级作业", "主井井口"},
                new String[]{"导入-B级支护", "日常生产", "支护班", "2026-12-01 08:00:00", "2026-12-01 17:00:00",
                        "2026-12-01", "2", "李四", "B 级作业", "二号采区"},
                new String[]{"导入-坏行", "日常生产", "支护班", "", "", "", "999", "王五", "", ""});

        JsonNode res = call(multipart("/api/mp/tasks/import")
                .file(new MockMultipartFile("file", "tasks.xlsx",
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", xlsx)), safety);
        assertThat(res.get("code").asInt()).isEqualTo(200);
        assertThat(res.get("data").get("successCount").asInt()).isEqualTo(2);
        assertThat(res.get("data").get("failCount").asInt()).isEqualTo(1);
        assertThat(res.get("data").get("errors").get(0).get("row").asInt()).isEqualTo(4);

        // 查列表确认业务规则生效
        JsonNode list = call(get("/api/mp/tasks")
                .param("page_number", "1").param("page_size", "50"), safety).get("data");
        JsonNode aTask = findByName(list, "导入-A级提升");
        JsonNode bTask = findByName(list, "导入-B级支护");
        assertThat(aTask.get("approvalStatus").asInt()).isEqualTo(0);
        assertThat(aTask.get("riskLevel").asText()).isEqualTo("A");
        assertThat(bTask.get("approvalStatus").asInt()).isEqualTo(1);
        assertThat(bTask.get("patrolListId").asLong()).isPositive();
    }

    @Test
    @DisplayName("导出的 xlsx 能被重新解析，列顺序与导入模板一致")
    void exportIsReadable() throws Exception {
        String safety = token("safety");
        call(post("/api/mp/tasks"), safety, Map.of("taskName", "导出用作业", "riskId", 2,
                "taskDate", java.time.LocalDate.now().toString()));

        MvcResult res = mockMvc.perform(get("/api/mp/tasks/export").header("authorization", safety))
                .andReturn();
        assertThat(res.getResponse().getStatus()).isEqualTo(200);
        byte[] bytes = res.getResponse().getContentAsByteArray();
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            Sheet sheet = wb.getSheetAt(0);
            Row header = sheet.getRow(0);
            for (int c = 0; c < HEADERS.length; c++) {
                assertThat(header.getCell(c).getStringCellValue()).isEqualTo(HEADERS[c]);
            }
            boolean found = false;
            for (int r = 1; r <= sheet.getLastRowNum(); r++) {
                if ("导出用作业".equals(sheet.getRow(r).getCell(0).getStringCellValue())) {
                    found = true;
                    assertThat(sheet.getRow(r).getCell(6).getStringCellValue()).isEqualTo("2");
                }
            }
            assertThat(found).isTrue();
        }
    }

    @Test
    @DisplayName("删除作业：待审批可由创建人删除；已通过审批的 409；非创建人且无审批权限 403")
    void deleteRules() throws Exception {
        String safety = token("safety");
        String supervisor = token("supervisor");
        String worker = token("worker");

        long pendingId = call(post("/api/mp/tasks"), safety,
                Map.of("taskName", "待删作业", "riskId", 1, "taskDate", "2026-12-02"))
                .get("data").get("id").asLong();

        // 非创建人、无审批权限 → 403
        assertThat(call(delete("/api/mp/tasks/" + pendingId), worker).get("code").asInt()).isEqualTo(403);

        // 创建人可删
        assertThat(call(delete("/api/mp/tasks/" + pendingId), safety).get("code").asInt()).isEqualTo(200);
        assertThat(call(get("/api/mp/tasks/" + pendingId), safety).get("code").asInt()).isEqualTo(404);

        // 已通过审批（B 级自动通过 + 已生成清单）→ 409
        long approvedId = call(post("/api/mp/tasks"), safety,
                Map.of("taskName", "已通过作业", "riskId", 2, "taskDate", "2026-12-02"))
                .get("data").get("id").asLong();
        JsonNode conflict = call(delete("/api/mp/tasks/" + approvedId), supervisor);
        assertThat(conflict.get("code").asInt()).isEqualTo(409);
    }

    /* ---------------- 辅助方法 ---------------- */

    private byte[] buildWorkbook(String[]... rows) throws Exception {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("作业导入");
            Row header = sheet.createRow(0);
            for (int c = 0; c < HEADERS.length; c++) {
                header.createCell(c).setCellValue(HEADERS[c]);
            }
            int r = 1;
            for (String[] data : rows) {
                Row row = sheet.createRow(r++);
                for (int c = 0; c < data.length; c++) {
                    row.createCell(c).setCellValue(data[c]);
                }
            }
            wb.write(out);
            return out.toByteArray();
        }
    }

    private JsonNode findByName(JsonNode list, String name) {
        for (JsonNode n : list) {
            if (name.equals(n.get("taskName").asText())) {
                return n;
            }
        }
        throw new AssertionError("列表中没有找到作业：" + name);
    }

    private JsonNode call(MockHttpServletRequestBuilder builder, String token) throws Exception {
        return call(builder, token, null);
    }

    private JsonNode call(MockHttpServletRequestBuilder builder, String token, Object body) throws Exception {
        builder.header("authorization", token);
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(body));
        }
        MvcResult result = mockMvc.perform(builder).andReturn();
        String json = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(json).as("响应体不应为空").isNotBlank();
        return objectMapper.readTree(json);
    }
}
