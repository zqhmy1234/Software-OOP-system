package com.rc.account;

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
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * 同学b 模块：用户账户与权限数据。
 *
 * <p>覆盖微信登录/员工绑定（本地模拟模式）、短信验证码、资料与密码修改、用户搜索、
 * 今日待办与权限数据。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql(scripts = {"/db/reset.sql", "/db/account_module.sql"},
        executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
class AccountModuleIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("微信登录：未绑定拒绝；绑定员工账号后可换 token 并访问 /me")
    void wechatBindAndLogin() throws Exception {
        // 未绑定 → 403
        JsonNode notBound = anon(post("/api/mp/login/weixin"), Map.of("code", "wx-code-1"));
        assertThat(notBound.get("code").asInt()).isEqualTo(403);
        assertThat(notBound.get("msg").asText()).contains("未绑定");

        // 账号密码错误 → 400
        JsonNode wrongPwd = anon(post("/api/mp/bindEmployeeAccount"),
                Map.of("user_name", "safety", "password", "bad-password", "code", "wx-code-1"));
        assertThat(wrongPwd.get("code").asInt()).isEqualTo(400);

        // 绑定成功
        JsonNode bound = anon(post("/api/mp/bindEmployeeAccount"),
                Map.of("user_name", "safety", "password", "123456", "code", "wx-code-1"));
        assertThat(bound.get("code").asInt()).isEqualTo(200);
        assertThat(bound.get("data").get("username").asText()).isEqualTo("safety");

        // 同一微信再绑 → 409
        JsonNode again = anon(post("/api/mp/bindEmployeeAccount"),
                Map.of("user_name", "worker", "password", "123456", "code", "wx-code-1"));
        assertThat(again.get("code").asInt()).isEqualTo(409);

        // 同一员工账号绑另一个微信 → 409
        JsonNode otherWechat = anon(post("/api/mp/bindEmployeeAccount"),
                Map.of("user_name", "safety", "password", "123456", "code", "wx-code-2"));
        assertThat(otherWechat.get("code").asInt()).isEqualTo(409);

        // 微信登录成功，拿到 token
        JsonNode login = anon(post("/api/mp/login/weixin"), Map.of("code", "wx-code-1"));
        assertThat(login.get("code").asInt()).isEqualTo(200);
        String token = login.get("data").get("token").asText();
        assertThat(token).isNotBlank();
        assertThat(login.get("data").get("user").get("username").asText()).isEqualTo("safety");

        // 用微信登录拿到的 token 访问 /me
        JsonNode me = call(get("/api/mp/me"), token);
        assertThat(me.get("data").get("username").asText()).isEqualTo("safety");
    }

    @Test
    @DisplayName("短信验证码：发送后校验通过；错误码 400；手机号格式错误 400")
    void smsCodeSendAndVerify() throws Exception {
        JsonNode badPhone = anon(post("/api/mp/smscode/send"), Map.of("phone_number", "12345"));
        assertThat(badPhone.get("code").asInt()).isEqualTo(400);

        JsonNode sent = anon(post("/api/mp/smscode/send"), Map.of("phone_number", "13800000002"));
        assertThat(sent.get("code").asInt()).isEqualTo(200);
        String code = sent.get("data").asText();
        assertThat(code).matches("\\d{6}");

        JsonNode wrong = anon(post("/api/mp/smscode/verify"),
                Map.of("phone_number", "13800000002", "code", "abcdef"));
        assertThat(wrong.get("code").asInt()).isEqualTo(400);

        JsonNode ok = anon(post("/api/mp/smscode/verify"),
                Map.of("phone_number", "13800000002", "code", code));
        assertThat(ok.get("code").asInt()).isEqualTo(200);
    }

    @Test
    @DisplayName("个人资料：改姓名/手机号后 /me 立即生效；修改密码后旧密码失效")
    void profileAndPassword() throws Exception {
        String token = login("safety");

        JsonNode updated = call(put("/api/mp/me"), token,
                Map.of("nickName", "李安全", "phone", "13900000002"));
        assertThat(updated.get("code").asInt()).isEqualTo(200);
        assertThat(updated.get("data").get("nickName").asText()).isEqualTo("李安全");
        assertThat(call(get("/api/mp/me"), token).get("data").get("nickName").asText())
                .isEqualTo("李安全");

        // 旧密码错误 → 400
        JsonNode wrongOld = call(post("/api/mp/me/password/change"), token,
                Map.of("old", "bad-old", "new", "abc12345"));
        assertThat(wrongOld.get("code").asInt()).isEqualTo(400);

        // 正常修改
        JsonNode changed = call(post("/api/mp/me/password/change"), token,
                Map.of("old", "123456", "new", "abc12345"));
        assertThat(changed.get("code").asInt()).isEqualTo(200);

        // 旧密码登录失败，新密码成功
        JsonNode oldLogin = anon(post("/api/mp/login"),
                Map.of("username", "safety", "password", "123456"));
        assertThat(oldLogin.get("code").asInt()).isEqualTo(401);
        JsonNode newLogin = anon(post("/api/mp/login"),
                Map.of("username", "safety", "password", "abc12345"));
        assertThat(newLogin.get("code").asInt()).isEqualTo(200);
    }

    @Test
    @DisplayName("用户搜索、权限数据与今日待办")
    void searchPermissionAndTodo() throws Exception {
        String supervisor = login("supervisor");

        JsonNode search = call(get("/api/mp/users/search").param("keyword", "安全"), supervisor);
        assertThat(search.get("code").asInt()).isEqualTo(200);
        assertThat(search.get("data").findValuesAsText("username")).contains("safety");

        JsonNode perms = call(get("/api/mp/me/permissions"), supervisor);
        assertThat(perms.get("data").get("roleCode").asText()).isEqualTo("SUPERVISOR");
        assertThat(perms.get("data").get("permissions").toString()).contains("trouble:audit");

        JsonNode roles = call(get("/api/mp/roles"), supervisor);
        assertThat(roles.get("data")).hasSize(4);

        // 待办：先清零
        JsonNode before = call(get("/api/mp/me/todo"), supervisor).get("data");
        assertThat(before.get("snapshotApproval").asLong()).isZero();
        assertThat(before.get("taskApproval").asLong()).isZero();

        // 员工上报一条随手拍 + 安全员建一条 A 级作业 → 主管待办出现
        String worker = login("worker");
        call(post("/api/mp/snapshots"), worker, Map.of("imgPath", "/files/t/s.jpg", "desc", "顶板有裂缝"));
        String safety = login("safety");
        call(post("/api/mp/tasks"), safety, Map.of("taskName", "待审提升作业", "riskId", 1,
                "taskDate", java.time.LocalDate.now().toString()));

        JsonNode after = call(get("/api/mp/me/todo"), supervisor).get("data");
        assertThat(after.get("snapshotApproval").asLong()).isEqualTo(1);
        assertThat(after.get("taskApproval").asLong()).isEqualTo(1);
        assertThat(after.get("total").asLong()).isEqualTo(2);

        // 普通员工的审批类待办恒为 0
        JsonNode workerTodo = call(get("/api/mp/me/todo"), worker).get("data");
        assertThat(workerTodo.get("snapshotApproval").asLong()).isZero();
        assertThat(workerTodo.get("taskApproval").asLong()).isZero();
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

    private JsonNode anon(MockHttpServletRequestBuilder builder, Object body) throws Exception {
        return call(builder, null, body);
    }

    private JsonNode call(MockHttpServletRequestBuilder builder, String token) throws Exception {
        return call(builder, token, null);
    }

    private JsonNode call(MockHttpServletRequestBuilder builder, String token, Object body) throws Exception {
        if (token != null) {
            builder.header("authorization", token);
        }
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
