package com.repairloop.seed;

import java.io.InputStream;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.repairloop.config.AppProperties;
import com.repairloop.domain.Compatibility;
import com.repairloop.domain.DeviceCategory;
import com.repairloop.domain.DeviceModel;
import com.repairloop.domain.DiagnosisRule;
import com.repairloop.domain.Part;
import com.repairloop.domain.PartQuality;
import com.repairloop.domain.RepairCategory;
import com.repairloop.domain.Role;
import com.repairloop.domain.User;
import com.repairloop.repository.CompatibilityRepository;
import com.repairloop.repository.DeviceModelRepository;
import com.repairloop.repository.DiagnosisRuleRepository;
import com.repairloop.repository.PartRepository;
import com.repairloop.repository.UserRepository;

import tools.jackson.databind.json.JsonMapper;

/**
 * Loads the reference catalogue (device models, parts, compatibility, diagnosis
 * rules) from seed/catalog.json into an empty database, and makes sure an
 * administrator exists. Idempotent: does nothing once data is present.
 */
@Component
@Order(1)
public class ReferenceDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ReferenceDataSeeder.class);

    record Catalog(List<ModelSeed> deviceModels, List<PartSeed> parts, List<RuleSeed> diagnosisRules) {
    }

    record ModelSeed(String key, DeviceCategory category, String brand, String modelName, Integer releaseYear,
                     BigDecimal replacementCost, Map<String, String> specs) {
    }

    record PartSeed(String partNumber, String name, RepairCategory category, DeviceCategory deviceCategory,
                    String brand, PartQuality quality, BigDecimal price, int stock, String supplierName,
                    int warrantyMonths, String description, Map<String, String> specs,
                    List<String> compatibleWith, Boolean verified) {
    }

    record RuleSeed(DeviceCategory deviceCategory, String symptomCode, String symptomLabel,
                    RepairCategory repairCategory, int weight, String keywords) {
    }

    private final DeviceModelRepository models;
    private final PartRepository parts;
    private final CompatibilityRepository compatibility;
    private final DiagnosisRuleRepository rules;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JsonMapper json;
    private final AppProperties props;

    public ReferenceDataSeeder(DeviceModelRepository models, PartRepository parts,
                               CompatibilityRepository compatibility, DiagnosisRuleRepository rules,
                               UserRepository users, PasswordEncoder encoder, JsonMapper json, AppProperties props) {
        this.models = models;
        this.parts = parts;
        this.compatibility = compatibility;
        this.rules = rules;
        this.users = users;
        this.encoder = encoder;
        this.json = json;
        this.props = props;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws Exception {
        ensureAdmin();
        if (models.count() > 0) {
            return;
        }
        Catalog catalog;
        try (InputStream in = new ClassPathResource("seed/catalog.json").getInputStream()) {
            catalog = json.readValue(in, Catalog.class);
        }
        Map<String, DeviceModel> byKey = new HashMap<>();
        for (ModelSeed s : catalog.deviceModels()) {
            DeviceModel m = new DeviceModel();
            m.setCategory(s.category());
            m.setBrand(s.brand());
            m.setModelName(s.modelName());
            m.setReleaseYear(s.releaseYear());
            m.setReplacementCost(s.replacementCost());
            m.setSpecs(new HashMap<>(s.specs()));
            byKey.put(s.key(), models.save(m));
        }
        int records = 0;
        for (PartSeed s : catalog.parts()) {
            Part p = new Part();
            p.setPartNumber(s.partNumber());
            p.setName(s.name());
            p.setCategory(s.category());
            p.setDeviceCategory(s.deviceCategory());
            p.setBrand(s.brand());
            p.setQuality(s.quality());
            p.setPrice(s.price());
            p.setStock(s.stock());
            p.setSupplierName(s.supplierName());
            p.setWarrantyMonths(s.warrantyMonths());
            p.setDescription(s.description());
            p.setSpecs(new HashMap<>(s.specs()));
            parts.save(p);
            if (s.compatibleWith() != null) {
                for (String key : s.compatibleWith()) {
                    Compatibility c = new Compatibility();
                    c.setDeviceModel(byKey.get(key));
                    c.setPart(p);
                    c.setVerified(Boolean.TRUE.equals(s.verified()));
                    compatibility.save(c);
                    records++;
                }
            }
        }
        for (RuleSeed s : catalog.diagnosisRules()) {
            DiagnosisRule r = new DiagnosisRule();
            r.setDeviceCategory(s.deviceCategory());
            r.setSymptomCode(s.symptomCode());
            r.setSymptomLabel(s.symptomLabel());
            r.setRepairCategory(s.repairCategory());
            r.setWeight(s.weight());
            r.setKeywords(s.keywords());
            rules.save(r);
        }
        log.info("Reference data loaded: {} device models, {} parts, {} compatibility records, {} diagnosis rules",
                byKey.size(), catalog.parts().size(), records, catalog.diagnosisRules().size());
    }

    private void ensureAdmin() {
        AppProperties.Seed seed = props.seed();
        if (users.countByRole(Role.ADMIN) > 0 || seed.adminEmail() == null || seed.adminEmail().isBlank()) {
            return;
        }
        String password = seed.adminPassword();
        boolean generated = password == null || password.isBlank();
        if (generated) {
            password = randomPassword();
        }
        User admin = new User();
        admin.setFullName("Platform Administrator");
        admin.setEmail(seed.adminEmail().trim().toLowerCase(Locale.ROOT));
        admin.setPasswordHash(encoder.encode(password));
        admin.setRole(Role.ADMIN);
        users.save(admin);
        if (generated) {
            log.warn("""

                    ================================================================
                     Bootstrap administrator created: {}
                     Generated password (shown only once): {}
                     Sign in and change it from the Account page.
                    ================================================================""", admin.getEmail(), password);
        } else {
            log.info("Bootstrap administrator created: {}", admin.getEmail());
        }
    }

    private static String randomPassword() {
        byte[] bytes = new byte[18];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
