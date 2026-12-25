package com.rc.patrol;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * 同学d 模块：数据库与巡查管理 —— 待查项查询、巡查统计、按日期区间查记录。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql(scripts = "/db/reset.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
class PatrolQueryIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private final Map<String, String> tokens = new HashMap<>();

    /** 建一条 B 级作业（自动通过并生成当日清单），返回 [taskId, patrolListId]。 */
    private long[] createTask(String safety, String name, int riskId, String date) throws Exception {
        JsonNode task = call(post("/api/mp/tasks"), safety, Map.of(
                "taskName", name, "riskId", riskId, "taskDate", date));
        assertThat(task.get("code").asInt()).isEqualTo(200);
        return new long[]{task.get("data").get("id").asLong(), task.get("data").get("patrolListId").asLong()};
    }

    private long firstItemId(String safety, long listId) throws Exception {
        return call(get("/api/mp/patrol/checklists/" + listId), safety)
                .get("data").get("items").get(0).get("id").asLong();
    }

    @Test
    @DisplayName("巡查统计：生成清单后完成率 0，完成巡检项后变 100")
    void statsFollowExecution() throws Exception {
        String safety = token("safety");
        long[] ids = createTask(safety, "统计用作业", 2, LocalDate.now().toString());

        JsonNode before = call(get("/api/mp/patrol/stats"), safety).get("data");
        assertThat(before.get("listTotal").asLong()).isEqualTo(1);
        assertThat(before.get("listFinished").asLong()).isZero();
        assertThat(before.get("completionRate").asDouble()).isEqualTo(0.0);
        assertThat(before.get("itemTotal").asLong()).isEqualTo(1);
        assertThat(before.get("itemChecked").asLong()).isZero();
        assertThat(before.get("checkedRate").asDouble()).isEqualTo(0.0);

        long itemId = firstItemId(safety, ids[1]);
        call(post("/api/mp/patrol/items/" + itemId + "/submit"), safety,
                Map.of("status", 2, "imgPath", "/files/t/1.jpg", "clientSubmitId", "d-stat-1"));

        JsonNode after = call(get("/api/mp/patrol/stats"), safety).get("data");
        assertThat(after.get("listFinished").asLong()).isEqualTo(1);
        assertThat(after.get("completionRate").asDouble()).isEqualTo(100.0);
        assertThat(after.get("itemChecked").asLong()).isEqualTo(1);
        assertThat(after.get("checkedRate").asDouble()).isEqualTo(100.0);
        assertThat(after.get("listOverdue").asLong()).isZero();
    }

    @Test
    @DisplayName("待查项列表跟随巡检项实时状态，并带点位/风险名称；可按状态与关键字筛选")
    void unverifiedRisksFollowItemStatus() throws Exception {
        String safety = token("safety");
        long[] ids = createTask(safety, "待查项作业", 2, LocalDate.now().toString());

        JsonNode list = call(get("/api/mp/patrol/unverified-risks").param("task_id", String.valueOf(ids[0])), safety)
                .get("data");
        assertThat(list).hasSize(1);
        JsonNode row = list.get(0);
        long unverifiedId = row.get("id").asLong();
        assertThat(row.get("pointName").asText()).isEqualTo("二号采区回风巷");
        assertThat(row.get("riskName").asText()).isEqualTo("采场顶板支护作业");
        assertThat(row.get("status").asInt()).isZero();

        // 巡检项提交为"发现隐患" → 待查项状态跟着变 3，并关联隐患
        long itemId = firstItemId(safety, ids[1]);
        call(post("/api/mp/patrol/items/" + itemId + "/submit"), safety,
                Map.of("status", 3, "imgPath", "/files/t/2.jpg", "desc", "顶板离层",
                        "clientSubmitId", "d-unverified-1"));

        JsonNode found = call(get("/api/mp/patrol/unverified-risks")
                .param("status", "3").param("keyword", "回风"), safety).get("data");
        assertThat(found).hasSize(1);
        assertThat(found.get(0).get("id").asLong()).isEqualTo(unverifiedId);
        assertThat(found.get(0).get("hiddenTroubleId").asLong()).isPositive();
        assertThat(found.get(0).get("handlerName").asText()).isNotBlank();

        JsonNode pending = call(get("/api/mp/patrol/unverified-risks").param("status", "0"), safety).get("data");
        assertThat(pending).isEmpty();

        JsonNode detail = call(get("/api/mp/patrol/unverified-risks/" + unverifiedId), safety).get("data");
        assertThat(detail.get("status").asInt()).isEqualTo(3);
        assertThat(detail.get("pointName").asText()).isEqualTo("二号采区回风巷");
    }

    @Test
    @DisplayName("按日期区间查巡查记录：只返回区间内的清单，过期状态已刷新")
    void recordsByDateRange() throws Exception {
        String safety = token("safety");
        createTask(safety, "历史作业", 2, "2026-12-01");
        createTask(safety, "今日作业", 2, LocalDate.now().toString());

        JsonNode oneDay = call(get("/api/mp/patrol/records")
                .param("start_date", "2026-12-01").param("end_date", "2026-12-01"), safety);
        assertThat(oneDay.get("total").asLong()).isEqualTo(1);
        JsonNode rec = oneDay.get("data").get(0);
        assertThat(rec.get("taskName").asText()).isEqualTo("历史作业");
        assertThat(rec.get("status").asInt()).isEqualTo(2); // 已过期
        assertThat(rec.get("totalCount").asInt()).isEqualTo(1);

        JsonNode range = call(get("/api/mp/patrol/records")
                .param("start_date", "2026-12-01").param("end_date", LocalDate.now().toString())
                .param("page_number", "1").param("page_size", "10"), safety);
        assertThat(range.get("total").asLong()).isEqualTo(2);

        JsonNode expired = call(get("/api/mp/patrol/records")
                .param("start_date", "2026-12-01").param("end_date", LocalDate.now().toString())
                .param("status", "2"), safety);
        assertThat(expired.get("total").asLong()).isEqualTo(1);
    }

    /* ---------------- 辅助方法 ---------------- */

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
