package com.rc.trouble;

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
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * 同学e 模块：随手拍隐患与文件服务 —— 隐患处理记录时间线与台账统计。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql(scripts = "/db/reset.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
class TroubleRecordIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private final Map<String, String> tokens = new HashMap<>();

    /** 走一遍随手拍 → 定性 → 审核 → 指派 → 整改 → 复查，返回隐患 id。 */
    private long fullLoop(String worker, String supervisor) throws Exception {
        long snapshotId = call(post("/api/mp/snapshots"), worker,
                Map.of("imgPath", "/files/t/snap.jpg", "desc", "皮带防护罩缺失", "location", "主运输巷"))
                .get("data").get("id").asLong();
        long troubleId = call(post("/api/mp/snapshots/" + snapshotId + "/review"), supervisor,
                Map.of("asTrouble", true, "reply", "核实为隐患"))
                .get("data").get("troubleId").asLong();
        call(post("/api/mp/troubles/" + troubleId + "/audit"), supervisor,
                Map.of("asTrouble", true, "opinion", "确认为隐患"));
        call(post("/api/mp/troubles/" + troubleId + "/assign"), supervisor,
                Map.of("handlerId", 4, "deadlineDays", 3, "opinion", "三日内整改"));
        call(post("/api/mp/troubles/" + troubleId + "/rectify"), worker,
                Map.of("desc", "已补齐防护罩", "imgPath", "/files/t/fix.jpg"));
        call(post("/api/mp/troubles/" + troubleId + "/review"), supervisor,
                Map.of("pass", true, "opinion", "复查通过"));
        return troubleId;
    }

    @Test
    @DisplayName("隐患时间线：五态每步都有记录；可按动作筛选处理记录")
    void timelineAndRecordQuery() throws Exception {
        String worker = token("worker");
        String supervisor = token("supervisor");
        long troubleId = fullLoop(worker, supervisor);

        JsonNode records = call(get("/api/mp/troubles/" + troubleId + "/records"), supervisor).get("data");
        assertThat(records.size()).isGreaterThanOrEqualTo(5);
        assertThat(records.get(0).get("action").asText()).isEqualTo("REPORT");
        assertThat(records.get(records.size() - 1).get("action").asText()).isEqualTo("REVIEW");
        assertThat(records.findValuesAsText("action"))
                .contains("REPORT", "AUDIT", "ASSIGN", "RECTIFY", "REVIEW");

        JsonNode assign = call(get("/api/mp/records")
                .param("action", "ASSIGN").param("page_number", "1").param("page_size", "10"), supervisor);
        assertThat(assign.get("code").asInt()).isEqualTo(200);
        assertThat(assign.get("total").asLong()).isEqualTo(1);
        assertThat(assign.get("data").get(0).get("troubleId").asLong()).isEqualTo(troubleId);

        assertThat(call(get("/api/mp/troubles/999999/records"), supervisor).get("code").asInt())
                .isEqualTo(404);
    }

    @Test
    @DisplayName("台账统计：闭环率、来源分布、平均闭环时长")
    void troubleStats() throws Exception {
        String worker = token("worker");
        String supervisor = token("supervisor");
        fullLoop(worker, supervisor);

        JsonNode stats = call(get("/api/mp/troubles/stats"), supervisor).get("data");
        assertThat(stats.get("total").asLong()).isEqualTo(1);
        assertThat(stats.get("closed").asLong()).isEqualTo(1);
        assertThat(stats.get("closedRate").asDouble()).isEqualTo(100.0);
        assertThat(stats.get("fromSnapshot").asLong()).isEqualTo(1);
        assertThat(stats.get("overdue").asLong()).isZero();
        assertThat(stats.get("avgCloseHours").isNumber()).isTrue();

        // 区间外应为 0
        JsonNode empty = call(get("/api/mp/troubles/stats")
                .param("start_date", "2020-01-01").param("end_date", "2020-01-02"), supervisor).get("data");
        assertThat(empty.get("total").asLong()).isZero();
        assertThat(empty.has("closedRate")).isFalse();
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
