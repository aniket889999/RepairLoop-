package com.repairloop.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.repairloop.jobs.JobLock;
import com.repairloop.service.EmailService;

/** Token revocation, brute-force lockout, password reset and change, and job leases. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AccountSecurityIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JobLock jobLock;

    @MockitoBean
    EmailService email;

    private ResultActions postJson(String url, String token, String body) throws Exception {
        var req = post(url).contentType(MediaType.APPLICATION_JSON).content(body);
        if (token != null) {
            req.header("Authorization", "Bearer " + token);
        }
        return mvc.perform(req);
    }

    private ResultActions me(String token) throws Exception {
        return mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token));
    }

    private String register(String email) throws Exception {
        String body = postJson("/api/auth/register", null, """
                {"fullName":"Sec User","email":"%s","password":"Password@1","role":"CUSTOMER"}""".formatted(email))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    private ResultActions login(String email, String password) throws Exception {
        return postJson("/api/auth/login", null, """
                {"email":"%s","password":"%s"}""".formatted(email, password));
    }

    @Test
    void logoutEverywhereRevokesIssuedTokens() throws Exception {
        String token = register("sec-logout@test.dev");
        me(token).andExpect(status().isOk());
        postJson("/api/auth/logout-all", token, "").andExpect(status().isNoContent());
        me(token).andExpect(status().isUnauthorized());
        login("sec-logout@test.dev", "Password@1").andExpect(status().isOk());
    }

    @Test
    void accountLocksAfterRepeatedWrongPasswords() throws Exception {
        register("sec-lock@test.dev");
        for (int i = 0; i < 5; i++) {
            login("sec-lock@test.dev", "wrong-password").andExpect(status().isUnauthorized());
        }
        // Even the right password is refused while the account is locked
        login("sec-lock@test.dev", "Password@1").andExpect(status().isLocked());
        // Unknown accounts give the same answer as a wrong password
        login("nobody@test.dev", "whatever1").andExpect(status().isUnauthorized());
    }

    @Test
    void passwordResetWorksOnceAndRevokesOldTokens() throws Exception {
        String oldToken = register("sec-reset@test.dev");

        postJson("/api/auth/forgot-password", null, "{\"email\":\"sec-reset@test.dev\"}")
                .andExpect(status().isAccepted());
        // Same answer for an unknown email: no account enumeration
        postJson("/api/auth/forgot-password", null, "{\"email\":\"ghost@test.dev\"}")
                .andExpect(status().isAccepted());

        ArgumentCaptor<String> bodyCaptor = ArgumentCaptor.forClass(String.class);
        verify(email).send(eq("sec-reset@test.dev"), anyString(), bodyCaptor.capture());
        Matcher m = Pattern.compile("reset-password\\?token=([A-Za-z0-9_-]+)").matcher(bodyCaptor.getValue());
        assertThat(m.find()).isTrue();
        String resetToken = m.group(1);

        String reset = "{\"token\":\"" + resetToken + "\",\"newPassword\":\"BrandNew@123\"}";
        postJson("/api/auth/reset-password", null, reset).andExpect(status().isOk());
        postJson("/api/auth/reset-password", null, reset).andExpect(status().isBadRequest());   // single use

        me(oldToken).andExpect(status().isUnauthorized());
        login("sec-reset@test.dev", "Password@1").andExpect(status().isUnauthorized());
        login("sec-reset@test.dev", "BrandNew@123").andExpect(status().isOk());
    }

    @Test
    void changePasswordIssuesNewTokenAndRevokesOthers() throws Exception {
        String token = register("sec-change@test.dev");
        postJson("/api/auth/change-password", token,
                "{\"currentPassword\":\"nope-nope\",\"newPassword\":\"Another@123\"}")
                .andExpect(status().isBadRequest());
        String body = postJson("/api/auth/change-password", token,
                "{\"currentPassword\":\"Password@1\",\"newPassword\":\"Another@123\"}")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String fresh = JsonPath.read(body, "$.token");
        me(token).andExpect(status().isUnauthorized());
        me(fresh).andExpect(status().isOk());
    }

    @Test
    void publicConfigHidesDemoModeByDefault() throws Exception {
        mvc.perform(get("/api/auth/config")).andExpect(status().isOk())
                .andExpect(jsonPath("$.demoMode").value(false));
    }

    @Test
    void jobLeaseIsExclusive() {
        String result = jobLock.runExclusively("test-job", Duration.ofMinutes(5),
                () -> jobLock.runExclusively("test-job", Duration.ofMinutes(5), () -> "inner ran"));
        assertThat(result).isNull();   // the outer run holds the lease, so the inner one is skipped
    }
}
