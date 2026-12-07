package com.repairloop.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;
import com.repairloop.jobs.ScheduledJobs;

/**
 * End-to-end flow through the real HTTP layer, security, services and an
 * in-memory database migrated by Flyway with the seeded reference catalogue.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RepairFlowIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ScheduledJobs jobs;

    private String register(String name, String email, String role, String extra) throws Exception {
        String body = """
                {"fullName":"%s","email":"%s","password":"Password@1","role":"%s"%s}"""
                .formatted(name, email, role, extra == null ? "" : "," + extra);
        MvcResult r = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn();
        return JsonPath.read(r.getResponse().getContentAsString(), "$.token");
    }

    private static <B extends AbstractMockHttpServletRequestBuilder<B>> B auth(B b, String token) {
        return b.header("Authorization", "Bearer " + token);
    }

    private String json(MockHttpServletRequestBuilder b) throws Exception {
        return mvc.perform(b).andReturn().getResponse().getContentAsString();
    }

    private Number modelId(String brand, String model) throws Exception {
        String body = json(get("/api/catalog/models").param("category", "LAPTOP").param("brand", brand));
        List<Number> ids = JsonPath.read(body, "$[?(@.modelName == '" + model + "')].id");
        return ids.get(0);
    }

    @Test
    void fullRepairLifecycle() throws Exception {
        String customer = register("Test Customer", "flow-customer@test.dev", "CUSTOMER", null);
        String tech = register("Test Tech", "flow-tech@test.dev", "TECHNICIAN", """
                "businessName":"Flow Fixers","latitude":12.93,"longitude":77.62,"yearsExperience":5,
                "labourRate":500,"skills":["KEYBOARD","SCREEN"],"deviceCategories":["LAPTOP"]""");
        String rival = register("Rival Tech", "flow-rival@test.dev", "TECHNICIAN", """
                "skills":["KEYBOARD"],"deviceCategories":["LAPTOP"]""");

        // Module 1: register a device
        Number loq = modelId("Lenovo", "LOQ 15IRH8");
        String device = json(auth(post("/api/devices"), customer).contentType(MediaType.APPLICATION_JSON)
                .content("{\"deviceModelId\":" + loq + ",\"nickname\":\"Gaming laptop\",\"purchaseYear\":2024}"));
        Number deviceId = JsonPath.read(device, "$.id");

        // Module 2: live diagnosis preview
        mvc.perform(post("/api/diagnosis/preview").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deviceModelId\":" + loq + ",\"symptoms\":[\"KEYS_NOT_WORKING\"]}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].category").value("KEYBOARD"));

        // Submit: auto-diagnosed straight away
        String created = json(auth(post("/api/repairs"), customer).contentType(MediaType.APPLICATION_JSON).content("""
                {"deviceId":%s,"title":"Keyboard broken","description":"Some keys do not respond",
                 "symptoms":["KEYS_NOT_WORKING"],"latitude":12.92,"longitude":77.61}""".formatted(deviceId)));
        Number repairId = JsonPath.read(created, "$.summary.id");
        assertThat((String) JsonPath.read(created, "$.summary.status")).isEqualTo("DIAGNOSED");
        assertThat((String) JsonPath.read(created, "$.summary.primaryCategory")).isEqualTo("KEYBOARD");

        // Second open request for the same device is rejected
        mvc.perform(auth(post("/api/repairs"), customer).contentType(MediaType.APPLICATION_JSON).content("""
                {"deviceId":%s,"title":"again","description":"again"}""".formatted(deviceId)))
                .andExpect(status().isConflict());

        // Image upload with magic-number check
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};
        mvc.perform(auth(multipart("/api/repairs/" + repairId + "/images")
                        .file(new MockMultipartFile("files", "a.png", "image/png", png)), customer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.images.length()").value(1));
        mvc.perform(auth(multipart("/api/repairs/" + repairId + "/images")
                        .file(new MockMultipartFile("files", "a.png", "image/png", "not an image".getBytes())), customer))
                .andExpect(status().isBadRequest());

        // Module 3: compatible parts for the diagnosed category
        String partsJson = json(auth(get("/api/repairs/" + repairId + "/compatible-parts"), customer));
        List<String> types = JsonPath.read(partsJson, "$[*].matchType");
        assertThat(types).contains("VERIFIED", "SPEC_MATCH");
        Number oemKeyboard = JsonPath.read(partsJson, "$[0].part.id");

        // Technician sees the job and quotes
        mvc.perform(auth(get("/api/technician/jobs/open"), tech)).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].repair.id", hasItem(repairId.intValue())));
        String est = json(auth(post("/api/repairs/" + repairId + "/estimates"), tech)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"labourCost\":800,\"partId\":" + oemKeyboard + ",\"estimatedDays\":2,\"warrantyDays\":90}"));
        Number estimateId = JsonPath.read(est, "$.id");
        assertThat(((Number) JsonPath.read(est, "$.totalCost")).doubleValue()).isEqualTo(4200.0);
        json(auth(post("/api/repairs/" + repairId + "/estimates"), rival).contentType(MediaType.APPLICATION_JSON)
                .content("{\"labourCost\":5000,\"estimatedDays\":3,\"warrantyDays\":30}"));

        // Module 4: recommendations and Module 6: repair vs replace
        mvc.perform(auth(get("/api/repairs/" + repairId + "/recommendations"), customer))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].technician.businessName").value("Flow Fixers"))
                .andExpect(jsonPath("$[0].quoted").value(true));
        mvc.perform(auth(get("/api/repairs/" + repairId + "/repair-vs-replace"), customer))
                .andExpect(jsonPath("$.analysis.recommendation").value("REPAIR"))
                .andExpect(jsonPath("$.analysis.repairCost").value(4200.0));

        // Technician cannot start before approval
        mvc.perform(auth(post("/api/repairs/" + repairId + "/start"), tech)).andExpect(status().isForbidden());

        // Accept, start, complete
        mvc.perform(auth(post("/api/repairs/" + repairId + "/estimates/" + estimateId + "/accept"), customer))
                .andExpect(jsonPath("$.summary.status").value("ESTIMATE_APPROVED"))
                .andExpect(jsonPath("$.estimates[?(@.businessName == 'Rival Tech Repairs')].status").value("REJECTED"));
        mvc.perform(auth(post("/api/repairs/" + repairId + "/complete"), tech)).andExpect(status().isConflict());
        mvc.perform(auth(post("/api/repairs/" + repairId + "/start"), tech))
                .andExpect(jsonPath("$.summary.status").value("IN_PROGRESS"));
        mvc.perform(auth(post("/api/repairs/" + repairId + "/complete"), tech))
                .andExpect(jsonPath("$.summary.status").value("COMPLETED"));

        // Review updates the technician rating
        mvc.perform(auth(post("/api/repairs/" + repairId + "/review"), customer).contentType(MediaType.APPLICATION_JSON)
                .content("{\"rating\":5,\"comment\":\"Great\"}")).andExpect(status().isCreated());
        mvc.perform(auth(post("/api/repairs/" + repairId + "/review"), customer).contentType(MediaType.APPLICATION_JSON)
                .content("{\"rating\":4}")).andExpect(status().isConflict());
        mvc.perform(auth(get("/api/technician/me"), tech))
                .andExpect(jsonPath("$.avgRating").value(5.0)).andExpect(jsonPath("$.completedJobs").value(1));

        // Module 5: the complete tracking history
        String detail = json(auth(get("/api/repairs/" + repairId), customer));
        List<String> steps = JsonPath.read(detail, "$.tracking[*].toStatus");
        assertThat(steps).containsExactly("SUBMITTED", "DIAGNOSED", "ESTIMATE_PROVIDED", "ESTIMATE_APPROVED",
                "IN_PROGRESS", "COMPLETED");

        // Notifications were generated automatically
        mvc.perform(auth(get("/api/notifications/unread-count"), customer))
                .andExpect(jsonPath("$.count").value(org.hamcrest.Matchers.greaterThan(4)));

        // Expiry job is a no-op here (estimate already decided)
        assertThat(jobs.expireEstimates()).isZero();
    }

    @Test
    void securityRules() throws Exception {
        String customer = register("Sec Customer", "sec-customer@test.dev", "CUSTOMER", null);
        mvc.perform(get("/api/repairs/mine")).andExpect(status().isUnauthorized());
        mvc.perform(auth(get("/api/admin/stats"), customer)).andExpect(status().isForbidden());
        mvc.perform(auth(get("/api/technician/me"), customer)).andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"fullName":"x","email":"x@test.dev","password":"Password@1","role":"ADMIN"}"""))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"fullName":"","email":"bad","password":"1","role":"CUSTOMER"}"""))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.email").exists());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"sec-customer@test.dev\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminCanManageCatalogueAndSeeStats() throws Exception {
        MvcResult login = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"admin@repairloop.dev\",\"password\":\"Admin@123\"}")).andReturn();
        String admin = JsonPath.read(login.getResponse().getContentAsString(), "$.token");
        mvc.perform(auth(get("/api/admin/stats"), admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.deviceModels").value(org.hamcrest.Matchers.greaterThan(20)));
        mvc.perform(auth(post("/api/admin/diagnosis-rules"), admin).contentType(MediaType.APPLICATION_JSON).content("""
                {"deviceCategory":"LAPTOP","symptomCode":"HINGE_BROKEN","symptomLabel":"Broken hinge",
                 "repairCategory":"GENERAL_INSPECTION","weight":8,"keywords":"hinge"}"""))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/catalog/symptoms").param("category", "LAPTOP"))
                .andExpect(jsonPath("$[*].code", hasItem("HINGE_BROKEN")));
    }
}
