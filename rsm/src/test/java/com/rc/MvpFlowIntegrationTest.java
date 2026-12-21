package com.rc;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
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
 * MVP 主线的集成测试：每条 backlog 一个用例，全部走真实 HTTP 层与真实数据库。
 *
 * <p>依赖本机 MySQL 的 {@code rsm_mvp_test} 库（表结构来自 mysql_init/01_schema.sql），
 * 每个用例前由 {@code db/reset.sql} 重置数据。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql(scripts = "/db/reset.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
class MvpFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private final Map<String, String> tokens = new HashMap<>();

    @BeforeEach
    void loginAll() throws Exception {
        tokens.put("admin", login("admin"));
        tokens.put("safety", login("safety"));
        tokens.put("supervisor", login("supervisor"));
        tokens.put("worker", login("worker"));
    }

    @Test
    @DisplayName("BL-01 作业必须关联风险；A 级待审批，审批后记录人与时间")
    void taskRequiresRiskAndALevelNeedsApproval() throws Exception {
        // 不关联风险 → 400
        JsonNode noRisk = call(post("/api/mp/tasks"), "safety",
                Map.of("taskName", "缺风险的作业"));
        assertThat(noRisk.get("code").asInt()).isEqualTo(400);

        // A 级 → 待审批，且此时不应生成清单
        JsonNode created = call(post("/api/mp/tasks"), "safety", taskBody("A 级提升作业", 1));
        assertThat(created.get("code").asInt()).isEqualTo(200);
        long taskId = created.get("data").get("id").asLong();
        assertThat(created.get("data").get("approvalStatus").asInt()).isEqualTo(0);
        assertThat(created.get("data").has("patrolListId")).isFalse();

        // 安全员不能审批（403）
        JsonNode forbidden = call(post("/api/mp/tasks/" + taskId + "/approve"), "safety",
                Map.of("opinion", "自己批自己"));
        assertThat(forbidden.get("code").asInt()).isEqualTo(403);

        JsonNode approved = call(post("/api/mp/tasks/" + taskId + "/approve"), "supervisor",
                Map.of("opinion", "风险措施已落实"));
        assertThat(approved.get("data").get("approvalStatus").asInt()).isEqualTo(1);
        assertThat(approved.get("data").get("reviewer").asText()).isNotBlank();
        assertThat(approved.get("data").get("reviewTime").asText()).isNotBlank();
        assertThat(approved.get("data").get("reviewOpinion").asText()).isEqualTo("风险措施已落实");
        assertThat(approved.get("data").get("patrolListId").asLong()).isPositive();
    }

    @Test
    @DisplayName("BL-01 BL-02 B 级作业自动通过，并自动生成当日清单与巡检项")
    void bLevelTaskAutoApprovesAndGeneratesChecklist() throws Exception {
        JsonNode created = call(post("/api/mp/tasks"), "safety", taskBody("B 级支护作业", 2));
        assertThat(created.get("data").get("approvalStatus").asInt()).isEqualTo(1);
        assertThat(created.get("data").get("reviewOpinion").asText()).contains("自动通过");
        long listId = created.get("data").get("patrolListId").asLong();

        JsonNode list = call(get("/api/mp/patrol/checklists/" + listId), "safety");
        assertThat(list.get("data").get("status").asInt()).isEqualTo(0);
        assertThat(list.get("data").get("taskName").asText()).isEqualTo("B 级支护作业");
        JsonNode items = list.get("data").get("items");
        assertThat(items).hasSize(1); // 风险 2 下只有一个巡查点
        assertThat(items.get(0).get("checkItem").asText()).isNotBlank();
        assertThat(items.get(0).get("pointName").asText()).isEqualTo("二号采区回风巷");
    }

    @Test
    @DisplayName("BL-02 重复补生成不会重复建清单/巡检项")
    void generationIsIdempotent() throws Exception {
        long taskId = call(post("/api/mp/tasks"), "safety", taskBody("幂等测试作业", 2))
                .get("data").get("id").asLong();
        long firstList = call(post("/api/mp/tasks/" + taskId + "/generate"), "admin")
                .get("data").get("patrolListId").asLong();
        long secondList = call(post("/api/mp/tasks/" + taskId + "/generate"), "admin")
                .get("data").get("patrolListId").asLong();
        assertThat(secondList).isEqualTo(firstList);

        JsonNode items = call(get("/api/mp/patrol/checklists/" + firstList), "admin")
                .get("data").get("items");
        assertThat(items).hasSize(1);
    }

    @Test
    @DisplayName("BL-03 每项必拍；发现隐患自动建单；清单完成后状态推进")
    void patrolItemRequiresPhotoAndCreatesTrouble() throws Exception {
        long listId = call(post("/api/mp/tasks"), "safety", taskBody("A 级巡查作业", 1))
                .get("data").get("id").asLong();
        JsonNode approved = call(post("/api/mp/tasks/" + listId + "/approve"), "supervisor",
                Map.of("opinion", "同意"));
        long checklistId = approved.get("data").get("patrolListId").asLong();

        JsonNode items = call(get("/api/mp/patrol/checklists/" + checklistId), "safety")
                .get("data").get("items");
        assertThat(items).hasSize(2); // 风险 1 下两个巡查点
        long itemA = items.get(0).get("id").asLong();
        long itemB = items.get(1).get("id").asLong();

        // 不带图片 → 400
        JsonNode noPhoto = call(post("/api/mp/patrol/items/" + itemA + "/submit"), "safety",
                Map.of("status", 2));
        assertThat(noPhoto.get("code").asInt()).isEqualTo(400);

        // 正常提交
        JsonNode ok = call(post("/api/mp/patrol/items/" + itemA + "/submit"), "safety",
                Map.of("status", 2, "imgPath", "/files/t/1.jpg", "clientSubmitId", "c-1"));
        assertThat(ok.get("code").asInt()).isEqualTo(200);

        // 同一 clientSubmitId 再提交 → 幂等成功
        JsonNode again = call(post("/api/mp/patrol/items/" + itemA + "/submit"), "safety",
                Map.of("status", 2, "imgPath", "/files/t/1.jpg", "clientSubmitId", "c-1"));
        assertThat(again.get("code").asInt()).isEqualTo(200);
        assertThat(again.get("msg").asText()).contains("已提交");

        // 换一个 clientSubmitId 重复提交 → 409
        JsonNode conflict = call(post("/api/mp/patrol/items/" + itemA + "/submit"), "safety",
                Map.of("status", 2, "imgPath", "/files/t/1.jpg", "clientSubmitId", "c-x"));
        assertThat(conflict.get("code").asInt()).isEqualTo(409);

        // 发现隐患 → 自动建单
        JsonNode found = call(post("/api/mp/patrol/items/" + itemB + "/submit"), "safety",
                Map.of("status", 3, "imgPath", "/files/t/2.jpg", "desc", "限位失灵",
                        "clientSubmitId", "c-2"));
        long troubleId = found.get("data").get("hiddenTroubleId").asLong();
        assertThat(troubleId).isPositive();

        JsonNode after = call(get("/api/mp/patrol/checklists/" + checklistId), "safety").get("data");
        assertThat(after.get("status").asInt()).isEqualTo(1); // 已完成
        assertThat(after.get("checkedCount").asInt()).isEqualTo(2);
        assertThat(after.get("hiddenTroubleCount").asInt()).isEqualTo(1);

        JsonNode trouble = call(get("/api/mp/troubles/" + troubleId), "supervisor").get("data");
        assertThat(trouble.get("trouble").get("status").asInt()).isEqualTo(0);
        assertThat(trouble.get("trouble").get("source").asInt()).isEqualTo(0);
    }

    @Test
    @DisplayName("BL-04 隐患五态闭环：非法迁移 409，每步留痕")
    void hiddenTroubleFiveStates() throws Exception {
        long troubleId = createTrouble();

        // 待审核直接指派 → 409
        JsonNode illegal = call(post("/api/mp/troubles/" + troubleId + "/assign"), "supervisor",
                Map.of("handlerId", 4, "deadlineDays", 3));
        assertThat(illegal.get("code").asInt()).isEqualTo(409);

        call(post("/api/mp/troubles/" + troubleId + "/audit"), "supervisor",
                Map.of("asTrouble", true, "opinion", "确认为隐患"));
        assertThat(statusOf(troubleId)).isEqualTo(1);

        call(post("/api/mp/troubles/" + troubleId + "/assign"), "supervisor",
                Map.of("handlerId", 4, "deadlineDays", 3, "opinion", "三日内整改"));
        JsonNode assigned = troubleOf(troubleId);
        assertThat(assigned.get("status").asInt()).isEqualTo(2);
        assertThat(assigned.get("handlerId").asLong()).isEqualTo(4L);
        assertThat(assigned.get("deadline").asText()).isNotBlank();

        // 整改人能查到自己的任务
        JsonNode mine = call(get("/api/mp/me/troubles"), "worker").get("data");
        boolean found = false;
        for (JsonNode n : mine) {
            if (n.get("id").asLong() == troubleId) {
                found = true;
            }
        }
        assertThat(found).isTrue();

        call(post("/api/mp/troubles/" + troubleId + "/rectify"), "worker",
                Map.of("desc", "已补打支柱", "imgPath", "/files/t/fix.jpg"));
        assertThat(statusOf(troubleId)).isEqualTo(3);

        call(post("/api/mp/troubles/" + troubleId + "/review"), "supervisor",
                Map.of("pass", true, "opinion", "复查通过"));
        JsonNode closed = troubleOf(troubleId);
        assertThat(closed.get("status").asInt()).isEqualTo(4);
        assertThat(closed.get("closeType").asInt()).isEqualTo(1);
        assertThat(closed.get("closeTime").asText()).isNotBlank();

        JsonNode records = call(get("/api/mp/troubles/" + troubleId), "supervisor")
                .get("data").get("records");
        assertThat(records.size()).isGreaterThanOrEqualTo(5);
        assertThat(records.get(0).get("action").asText()).isEqualTo("REPORT");
    }

    @Test
    @DisplayName("BL-05 随手拍一句话可提交；定性为隐患只生成一条")
    void snapshotReviewCreatesTroubleOnce() throws Exception {
        JsonNode snap = call(post("/api/mp/snapshots"), "worker",
                Map.of("imgPath", "/files/t/snap.jpg", "desc", "皮带防护罩缺失",
                        "location", "主运输巷 120m"));
        assertThat(snap.get("code").asInt()).isEqualTo(200);
        long snapId = snap.get("data").get("id").asLong();
        assertThat(snap.get("data").get("status").asInt()).isEqualTo(0);

        JsonNode reviewed = call(post("/api/mp/snapshots/" + snapId + "/review"), "supervisor",
                Map.of("asTrouble", true, "reply", "核实为隐患"));
        long troubleId = reviewed.get("data").get("troubleId").asLong();
        assertThat(troubleId).isPositive();

        JsonNode trouble = troubleOf(troubleId);
        assertThat(trouble.get("source").asInt()).isEqualTo(1);
        assertThat(trouble.get("status").asInt()).isEqualTo(0);

        // 重复定性 → 409，不会生成第二条
        JsonNode again = call(post("/api/mp/snapshots/" + snapId + "/review"), "supervisor",
                Map.of("asTrouble", true));
        assertThat(again.get("code").asInt()).isEqualTo(409);
    }

    @Test
    @DisplayName("BL-05 定性为非隐患不产生隐患单")
    void snapshotAsNonTroubleDoesNotCreateTrouble() throws Exception {
        long snapId = call(post("/api/mp/snapshots"), "worker",
                Map.of("imgPath", "/files/t/s2.jpg", "desc", "看起来像问题"))
                .get("data").get("id").asLong();
        JsonNode reviewed = call(post("/api/mp/snapshots/" + snapId + "/review"), "supervisor",
                Map.of("asTrouble", false, "reply", "现场核实无问题"));
        assertThat(reviewed.get("data").get("property").asInt()).isEqualTo(1);
        assertThat(reviewed.get("data").has("troubleId")).isFalse();
    }

    @Test
    @DisplayName("BL-06 看板三个数字与库中数据一致")
    void dashboardNumbers() throws Exception {
        JsonNode empty = call(get("/api/mp/dashboard/today"), "admin").get("data");
        assertThat(empty.get("todayListTotal").asLong()).isZero();
        assertThat(empty.has("patrolCompletionRate")).isFalse(); // 无清单时完成率为 null

        // 造一张今日清单并完成一项，完成率应为 0（未全部完成）
        long taskId = call(post("/api/mp/tasks"), "safety", taskBody("看板作业", 2))
                .get("data").get("id").asLong();
        long listId = call(get("/api/mp/tasks/" + taskId), "safety")
                .get("data").get("patrolListId").asLong();

        JsonNode dash = call(get("/api/mp/dashboard/today"), "admin").get("data");
        assertThat(dash.get("todayListTotal").asLong()).isEqualTo(1);
        assertThat(dash.get("patrolCompletionRate").asDouble()).isEqualTo(0.0);
        assertThat(dash.get("todayALevelTaskCount").asLong()).isZero();

        // 全部查完 → 100%
        JsonNode items = call(get("/api/mp/patrol/checklists/" + listId), "safety")
                .get("data").get("items");
        call(post("/api/mp/patrol/items/" + items.get(0).get("id").asLong() + "/submit"), "safety",
                Map.of("status", 2, "imgPath", "/files/t/d.jpg", "clientSubmitId", "d-1"));

        JsonNode dash2 = call(get("/api/mp/dashboard/today"), "admin").get("data");
        assertThat(dash2.get("patrolCompletionRate").asDouble()).isEqualTo(100.0);
    }

    @Test
    @DisplayName("认证：无 token 401；普通员工越权 403")
    void authenticationAndAuthorization() throws Exception {
        MvcResult noToken = mockMvc.perform(get("/api/mp/me")).andReturn();
        assertThat(noToken.getResponse().getStatus()).isEqualTo(401);

        JsonNode forbidden = call(post("/api/mp/risks"), "worker",
                Map.of("riskName", "越权风险", "riskLevel", "A"));
        assertThat(forbidden.get("code").asInt()).isEqualTo(403);
    }

    /* ---------------- 辅助方法 ---------------- */

    private String login(String username) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/mp/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("username", username, "password", "123456"))))
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        return body.get("data").get("token").asText();
    }

    private JsonNode call(MockHttpServletRequestBuilder builder, String user) throws Exception {
        return call(builder, user, null);
    }

    private JsonNode call(MockHttpServletRequestBuilder builder, String user, Object body) throws Exception {
        builder.header("authorization", tokens.get(user));
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(body));
        }
        MvcResult result = mockMvc.perform(builder).andReturn();
        String json = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(json).as("响应体不应为空").isNotBlank();
        return objectMapper.readTree(json);
    }

    private Map<String, Object> taskBody(String name, long riskId) {
        Map<String, Object> body = new HashMap<>();
        body.put("taskName", name);
        body.put("riskId", riskId);
        body.put("taskDate", LocalDate.now().toString());
        body.put("deptName", "测试班组");
        body.put("mandateHolder", "赵师傅");
        return body;
    }

    /** 造一条待审核隐患：B 级作业 → 完成巡查 → 发现隐患。 */
    private long createTrouble() throws Exception {
        long taskId = call(post("/api/mp/tasks"), "safety", taskBody("隐患来源作业", 2))
                .get("data").get("id").asLong();
        long listId = call(get("/api/mp/tasks/" + taskId), "safety")
                .get("data").get("patrolListId").asLong();
        JsonNode items = call(get("/api/mp/patrol/checklists/" + listId), "safety")
                .get("data").get("items");
        return call(post("/api/mp/patrol/items/" + items.get(0).get("id").asLong() + "/submit"),
                "safety",
                Map.of("status", 3, "imgPath", "/files/t/x.jpg", "desc", "顶板离层",
                        "clientSubmitId", "ct-" + taskId))
                .get("data").get("hiddenTroubleId").asLong();
    }

    private JsonNode troubleOf(long id) throws Exception {
        return call(get("/api/mp/troubles/" + id), "supervisor").get("data").get("trouble");
    }

    private int statusOf(long id) throws Exception {
        return troubleOf(id).get("status").asInt();
    }
}
