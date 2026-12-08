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

        // Cost estimate before submitting (public)
        String preview = json(post("/api/analysis/cost-estimate").contentType(MediaType.APPLICATION_JSON)
                .content("{\"deviceModelId\":" + loq + ",\"symptoms\":[\"KEYS_NOT_WORKING\"]}"));
        assertThat((String) JsonPath.read(preview, "$.repairCategory")).isEqualTo("KEYBOARD");
        assertThat(((Number) JsonPath.read(preview, "$.total")).doubleValue()).isPositive();
        List<String> lineCodes = JsonPath.read(preview, "$.lines[*].code");
        assertThat(lineCodes).contains("PARTS", "LABOUR", "INSPECTION");

        // Stage 1: request submitted with diagnosis and a stored estimate
        String created = json(auth(post("/api/repairs"), customer).contentType(MediaType.APPLICATION_JSON).content("""
                {"deviceId":%s,"title":"Keyboard broken","description":"Some keys do not respond",
                 "symptoms":["KEYS_NOT_WORKING"],"latitude":12.92,"longitude":77.61}""".formatted(deviceId)));
        Number repairId = JsonPath.read(created, "$.summary.id");
        assertThat((String) JsonPath.read(created, "$.summary.status")).isEqualTo("SUBMITTED");
        assertThat((String) JsonPath.read(created, "$.summary.primaryCategory")).isEqualTo("KEYBOARD");
        assertThat((String) JsonPath.read(created, "$.diagnosis[0].explanation")).isNotBlank();
        List<String> nextSteps = JsonPath.read(created, "$.diagnosis[0].nextSteps");
        assertThat(nextSteps).isNotEmpty();
        double estimatedTotal = ((Number) JsonPath.read(created, "$.costEstimate.total")).doubleValue();
        assertThat(estimatedTotal).isPositive();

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

        // Module 4: recommendations with reasons and per-technician cost
        String recs = json(auth(get("/api/repairs/" + repairId + "/recommendations"), customer));
        assertThat((String) JsonPath.read(recs, "$[0].technician.businessName")).isEqualTo("Flow Fixers");
        List<String> reasons = JsonPath.read(recs, "$[0].reasons");
        assertThat(reasons).isNotEmpty();
        assertThat(((Number) JsonPath.read(recs, "$[0].estimatedCost")).doubleValue()).isPositive();
        Number techId = JsonPath.read(json(auth(get("/api/technician/me"), tech)), "$.id");
        Number rivalId = JsonPath.read(json(auth(get("/api/technician/me"), rival)), "$.id");

        // Technician cannot act before being assigned; only customer/admin can assign
        mvc.perform(auth(post("/api/repairs/" + repairId + "/inspect"), tech)).andExpect(status().isForbidden());
        mvc.perform(auth(post("/api/repairs/" + repairId + "/assign"), tech).contentType(MediaType.APPLICATION_JSON)
                .content("{\"technicianId\":" + techId + "}")).andExpect(status().isForbidden());

        // Stage 2: rival is assigned and declines, then the top technician is assigned
        mvc.perform(auth(post("/api/repairs/" + repairId + "/assign"), customer).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"technicianId\":" + rivalId + "}"))
                .andExpect(jsonPath("$.summary.status").value("TECHNICIAN_ASSIGNED"));
        mvc.perform(auth(post("/api/repairs/" + repairId + "/decline"), rival))
                .andExpect(jsonPath("$.summary.status").value("SUBMITTED"));
        mvc.perform(auth(post("/api/repairs/" + repairId + "/assign"), customer).contentType(MediaType.APPLICATION_JSON)
                .content("{\"technicianId\":" + rivalId + "}")).andExpect(status().isConflict());
        mvc.perform(auth(post("/api/repairs/" + repairId + "/assign"), customer).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"technicianId\":" + techId + "}"))
                .andExpect(jsonPath("$.summary.status").value("TECHNICIAN_ASSIGNED"))
                .andExpect(jsonPath("$.summary.technicianName").exists());
        mvc.perform(auth(get("/api/technician/jobs/assigned"), tech)).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(repairId.intValue())));

        // Quotation is only possible after inspection
        String quotation = "{\"inspectionFindings\":\"Membrane damaged by liquid\",\"partId\":" + oemKeyboard
                + ",\"labourCost\":800,\"additionalCharges\":200,\"additionalChargesNote\":\"Cleaning\","
                + "\"estimatedDays\":2,\"warrantyDays\":90}";
        mvc.perform(auth(post("/api/repairs/" + repairId + "/quotation"), tech).contentType(MediaType.APPLICATION_JSON)
                .content(quotation)).andExpect(status().isConflict());

        // Stage 3 and 4: inspection then quotation
        mvc.perform(auth(post("/api/repairs/" + repairId + "/inspect"), tech))
                .andExpect(jsonPath("$.summary.status").value("INSPECTION"));
        String est = json(auth(post("/api/repairs/" + repairId + "/quotation"), tech)
                .contentType(MediaType.APPLICATION_JSON).content(quotation));
        assertThat(((Number) JsonPath.read(est, "$.totalCost")).doubleValue()).isEqualTo(4400.0);

        // Estimate vs quotation comparison and Module 6: repair vs replace
        String quoted = json(auth(get("/api/repairs/" + repairId), customer));
        assertThat((String) JsonPath.read(quoted, "$.summary.status")).isEqualTo("QUOTATION_PROVIDED");
        assertThat((String) JsonPath.read(quoted, "$.costComparison.verdict")).isIn("IN_LINE", "ABOVE_ESTIMATE", "BELOW_ESTIMATE");
        assertThat(((Number) JsonPath.read(quoted, "$.costComparison.quoted")).doubleValue()).isEqualTo(4400.0);
        List<String> actions = JsonPath.read(quoted, "$.allowedActions");
        assertThat(actions).contains("APPROVE_QUOTATION", "REJECT_QUOTATION");
        mvc.perform(auth(get("/api/repairs/" + repairId + "/repair-vs-replace"), customer))
                .andExpect(jsonPath("$.analysis.recommendation").value("REPAIR"))
                .andExpect(jsonPath("$.analysis.repairCost").value(4400.0));

        // Stage 5 and 6: approve starts the repair, then complete
        mvc.perform(auth(post("/api/repairs/" + repairId + "/complete"), tech)).andExpect(status().isConflict());
        mvc.perform(auth(post("/api/repairs/" + repairId + "/quotation/approve"), customer))
                .andExpect(jsonPath("$.summary.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.summary.acceptedTotal").value(4400.0));
        mvc.perform(auth(post("/api/repairs/" + repairId + "/complete"), tech))
                .andExpect(jsonPath("$.summary.status").value("COMPLETED"));

        // Review updates the technician rating
        mvc.perform(auth(post("/api/repairs/" + repairId + "/review"), customer).contentType(MediaType.APPLICATION_JSON)
                .content("{\"rating\":5,\"comment\":\"Great\"}")).andExpect(status().isCreated());
        mvc.perform(auth(post("/api/repairs/" + repairId + "/review"), customer).contentType(MediaType.APPLICATION_JSON)
                .content("{\"rating\":4}")).andExpect(status().isConflict());
        mvc.perform(auth(get("/api/technician/me"), tech))
                .andExpect(jsonPath("$.avgRating").value(5.0)).andExpect(jsonPath("$.completedJobs").value(1));

        // Module 5: the complete tracking history comes from real status changes
        String detail = json(auth(get("/api/repairs/" + repairId), customer));
        List<String> steps = JsonPath.read(detail, "$.tracking[*].toStatus");
        assertThat(steps).containsExactly("SUBMITTED", "TECHNICIAN_ASSIGNED", "SUBMITTED", "TECHNICIAN_ASSIGNED",
                "INSPECTION", "QUOTATION_PROVIDED", "IN_PROGRESS", "COMPLETED");
        List<String> assignmentStatuses = JsonPath.read(detail, "$.assignments[*].status");
        assertThat(assignmentStatuses).containsExactlyInAnyOrder("DECLINED", "COMPLETED");

        // Notifications were generated automatically
        mvc.perform(auth(get("/api/notifications/unread-count"), customer))
                .andExpect(jsonPath("$.count").value(org.hamcrest.Matchers.greaterThan(4)));

        // Impact dashboard counts the completed repair
        mvc.perform(get("/api/impact")).andExpect(status().isOk())
                .andExpect(jsonPath("$.devicesRepaired").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.assumptions").isNotEmpty());

        // Reminder job runs without error
        assertThat(jobs.sendReminders()).isGreaterThanOrEqualTo(0);
    }

    @Test
    void rejectedQuotationReleasesTechnicianAndReturnsToStageOne() throws Exception {
        String customer = register("Reject Customer", "reject-customer@test.dev", "CUSTOMER", null);
        String tech = register("Reject Tech", "reject-tech@test.dev", "TECHNICIAN", """
                "businessName":"Pricey Repairs","labourRate":900,"skills":["KEYBOARD"],"deviceCategories":["LAPTOP"]""");
        Number model = modelId("Lenovo", "IdeaPad Slim 5 14IAH8");
        Number deviceId = JsonPath.read(json(auth(post("/api/devices"), customer).contentType(MediaType.APPLICATION_JSON)
                .content("{\"deviceModelId\":" + model + "}")), "$.id");
        Number repairId = JsonPath.read(json(auth(post("/api/repairs"), customer).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"deviceId":%s,"title":"Keys stuck","description":"Several keys stuck",
                         "symptoms":["KEYS_NOT_WORKING"]}""".formatted(deviceId))), "$.summary.id");
        Number techId = JsonPath.read(json(auth(get("/api/technician/me"), tech)), "$.id");
        String base = "/api/repairs/" + repairId;

        mvc.perform(auth(post(base + "/assign"), customer).contentType(MediaType.APPLICATION_JSON)
                .content("{\"technicianId\":" + techId + "}")).andExpect(status().isOk());
        mvc.perform(auth(post(base + "/inspect"), tech)).andExpect(status().isOk());
        mvc.perform(auth(post(base + "/quotation"), tech).contentType(MediaType.APPLICATION_JSON).content("""
                {"inspectionFindings":"Keyboard needs replacing","labourCost":5000,"estimatedDays":3,"warrantyDays":30}"""))
                .andExpect(status().isCreated());

        // Only the customer may answer the quotation
        mvc.perform(auth(post(base + "/quotation/reject"), tech)).andExpect(status().isForbidden());
        mvc.perform(auth(post(base + "/quotation/reject"), customer).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\":\"Too expensive\"}"))
                .andExpect(jsonPath("$.summary.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.summary.technicianId").doesNotExist())
                .andExpect(jsonPath("$.quotations[0].status").value("REJECTED"))
                .andExpect(jsonPath("$.assignments[0].status").value("RELEASED"));

        // The released technician cannot be assigned to this request again
        mvc.perform(auth(post(base + "/assign"), customer).contentType(MediaType.APPLICATION_JSON)
                .content("{\"technicianId\":" + techId + "}")).andExpect(status().isConflict());
    }

    @Test
    void partsFinderReturnsOnlyCompatiblePartsWithFilters() throws Exception {
        Number loq = modelId("Lenovo", "LOQ 15IRH8");
        String all = json(get("/api/parts/finder").param("deviceModelId", loq.toString()));
        int total = JsonPath.read(all, "$.totalCompatible");
        assertThat(total).isPositive();
        List<String> availability = JsonPath.read(all, "$.parts[*].availability");
        assertThat(availability).allMatch(a -> List.of("IN_STOCK", "LOW_STOCK", "OUT_OF_STOCK").contains(a));
        List<String> statTypes = JsonPath.read(all, "$.priceComparison[*].category");
        assertThat(statTypes).contains("KEYBOARD");

        String cheap = json(get("/api/parts/finder").param("deviceModelId", loq.toString())
                .param("category", "KEYBOARD").param("inStockOnly", "true").param("maxPrice", "100000")
                .param("sort", "PRICE_ASC"));
        List<Number> prices = JsonPath.read(cheap, "$.parts[*].part.price");
        assertThat(prices).isNotEmpty();
        for (int i = 1; i < prices.size(); i++) {
            assertThat(prices.get(i).doubleValue()).isGreaterThanOrEqualTo(prices.get(i - 1).doubleValue());
        }
        List<String> cats = JsonPath.read(cheap, "$.parts[*].part.category");
        assertThat(cats).containsOnly("KEYBOARD");

        String none = json(get("/api/parts/finder").param("deviceModelId", loq.toString()).param("maxPrice", "1"));
        assertThat((List<?>) JsonPath.read(none, "$.parts")).isEmpty();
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
