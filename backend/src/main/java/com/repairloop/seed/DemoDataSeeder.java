package com.repairloop.seed;

import java.math.BigDecimal;
import java.util.EnumSet;

import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.repairloop.config.AppProperties;
import com.repairloop.domain.DeviceCategory;
import com.repairloop.domain.RepairCategory;
import com.repairloop.domain.Role;
import com.repairloop.repository.DeviceModelRepository;
import com.repairloop.repository.PartRepository;
import com.repairloop.repository.UserRepository;
import com.repairloop.security.AuthPrincipal;
import com.repairloop.service.AuthService;
import com.repairloop.service.DeviceService;
import com.repairloop.service.RepairService;
import com.repairloop.service.TechnicianService;
import com.repairloop.web.dto.AuthDtos.AuthResponse;
import com.repairloop.web.dto.AuthDtos.RegisterRequest;
import com.repairloop.web.dto.CatalogDtos.DeviceCreate;
import com.repairloop.web.dto.RepairDtos.EstimateCreate;
import com.repairloop.web.dto.RepairDtos.RepairCreate;
import com.repairloop.web.dto.RepairDtos.ReviewCreate;

/**
 * Builds a realistic demo marketplace (Bengaluru) by driving the real services,
 * so every demo repair has a genuine tracking history and notifications.
 * Runs only when app.seed.demo-data=true and no customer exists yet.
 */
@Component
@Order(2)
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    public static final String CUSTOMER_PASSWORD = "Customer@123";
    public static final String TECH_PASSWORD = "Tech@1234";

    private final AppProperties props;
    private final UserRepository users;
    private final AuthService auth;
    private final DeviceService devices;
    private final RepairService repairs;
    private final TechnicianService technicians;
    private final DeviceModelRepository models;
    private final PartRepository parts;

    public DemoDataSeeder(AppProperties props, UserRepository users, AuthService auth, DeviceService devices,
                          RepairService repairs, TechnicianService technicians, DeviceModelRepository models,
                          PartRepository parts) {
        this.props = props;
        this.users = users;
        this.auth = auth;
        this.devices = devices;
        this.repairs = repairs;
        this.technicians = technicians;
        this.models = models;
        this.parts = parts;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!props.seed().demoData() || users.countByRole(Role.CUSTOMER) > 0) {
            return;
        }
        // ---- technicians ----
        AuthPrincipal ravi = tech("Ravi Kumar", "ravi@repairloop.dev", "QuickFix Laptop Care", "Koramangala",
                12.9352, 77.6245, 8, 600, EnumSet.of(DeviceCategory.LAPTOP),
                EnumSet.of(RepairCategory.KEYBOARD, RepairCategory.SCREEN, RepairCategory.BATTERY,
                        RepairCategory.COOLING_FAN, RepairCategory.STORAGE, RepairCategory.MEMORY,
                        RepairCategory.SOFTWARE, RepairCategory.POWER_SUPPLY, RepairCategory.MOTHERBOARD), true);
        AuthPrincipal priya = tech("Priya Sharma", "priya@repairloop.dev", "MobileMedic", "Indiranagar",
                12.9784, 77.6408, 6, 450, EnumSet.of(DeviceCategory.SMARTPHONE, DeviceCategory.TABLET),
                EnumSet.of(RepairCategory.SCREEN, RepairCategory.BATTERY, RepairCategory.CHARGING_PORT,
                        RepairCategory.CAMERA, RepairCategory.SPEAKER, RepairCategory.SOFTWARE,
                        RepairCategory.WATER_DAMAGE), true);
        AuthPrincipal arjun = tech("Arjun Reddy", "arjun@repairloop.dev", "Reddy Electronics Service", "Whitefield",
                12.9698, 77.7500, 12, 700, EnumSet.of(DeviceCategory.LAPTOP, DeviceCategory.SMARTPHONE,
                        DeviceCategory.TABLET),
                EnumSet.of(RepairCategory.SCREEN, RepairCategory.BATTERY, RepairCategory.KEYBOARD,
                        RepairCategory.CHARGING_PORT, RepairCategory.MOTHERBOARD, RepairCategory.WATER_DAMAGE), true);
        AuthPrincipal meena = tech("Meena Iyer", "meena@repairloop.dev", "CoolCare Appliances", "Jayanagar",
                12.9250, 77.5938, 10, 550, EnumSet.of(DeviceCategory.REFRIGERATOR, DeviceCategory.WASHING_MACHINE,
                        DeviceCategory.AIR_CONDITIONER),
                EnumSet.of(RepairCategory.COMPRESSOR, RepairCategory.COOLING_FAN, RepairCategory.MOTOR,
                        RepairCategory.MOTHERBOARD, RepairCategory.POWER_SUPPLY, RepairCategory.GENERAL_INSPECTION), true);
        AuthPrincipal imran = tech("Imran Khan", "imran@repairloop.dev", "Vision TV Repairs", "Malleshwaram",
                13.0035, 77.5710, 9, 500, EnumSet.of(DeviceCategory.TELEVISION),
                EnumSet.of(RepairCategory.SCREEN, RepairCategory.POWER_SUPPLY, RepairCategory.MOTHERBOARD), true);
        AuthPrincipal sneha = tech("Sneha Patil", "sneha@repairloop.dev", "BudgetFix Hub", "HSR Layout",
                12.9116, 77.6474, 3, 350, EnumSet.of(DeviceCategory.LAPTOP, DeviceCategory.SMARTPHONE),
                EnumSet.of(RepairCategory.KEYBOARD, RepairCategory.BATTERY, RepairCategory.SCREEN,
                        RepairCategory.CHARGING_PORT, RepairCategory.SOFTWARE), false);

        // ---- customers ----
        AuthPrincipal aarav = customer("Aarav Mehta", "customer@repairloop.dev");
        AuthPrincipal diya = customer("Diya Nair", "diya@repairloop.dev");
        double[] btm = {12.9166, 77.6101};
        double[] hebbal = {13.0358, 77.5970};

        // A. Spec example: Lenovo LOQ keyboard - three quotations waiting for the customer to compare.
        Long loq = device(aarav, "Lenovo", "LOQ 15IRH8", "Gaming laptop", 2023);
        Long a = repair(aarav, loq, "Keyboard keys not working",
                "Several keys (E, R, space) stopped working and the keyboard backlight flickers. No liquid was spilled.",
                Set.of("KEYS_NOT_WORKING"), btm);
        quote(ravi, a, 800, "LN-5CB1L-KB", 2, 90, "Genuine Lenovo backlit keyboard, includes cleaning.");
        quote(sneha, a, 500, "GEN-LOQ15-KB", 3, 30, "Budget non-backlit replacement.");
        quote(arjun, a, 900, "LN-5CB1L-KB", 1, 120, "Same-day service with genuine part.");

        // B. iPhone 13 cracked screen - fully completed and reviewed.
        Long ip = device(aarav, "Apple", "iPhone 13", "My iPhone", 2022);
        Long b = repair(aarav, ip, "Cracked screen after a fall",
                "The glass is shattered at the top corner and touch is unresponsive in that area.",
                Set.of("CRACKED_SCREEN", "TOUCH_NOT_WORKING"), btm);
        Long bq = quote(priya, b, 1200, "AP-IP13-OLED", 1, 90, "Genuine pull OLED, True Tone preserved.");
        quote(arjun, b, 1500, "GEN-IP13-OLED", 1, 30, null);
        repairs.acceptEstimate(aarav, b, bq);
        repairs.start(priya, b, "Device received at the shop");
        repairs.complete(priya, b, "Screen replaced and tested; True Tone working");
        repairs.review(aarav, b, new ReviewCreate(5, "Quick and professional, phone looks new."));

        // C. Galaxy A54 battery - in progress.
        Long a54 = device(diya, "Samsung", "Galaxy A54 5G", null, 2023);
        Long c = repair(diya, a54, "Battery drains in a few hours",
                "Battery goes from 100% to 20% within 4 hours of light use and the phone gets warm.",
                Set.of("BATTERY_DRAIN"), hebbal);
        Long cq = quote(arjun, c, 600, "SM-EB-BA546", 1, 90, "OEM battery replacement.");
        quote(priya, c, 500, "SM-EB-BA546", 2, 90, null);
        repairs.acceptEstimate(diya, c, cq);
        repairs.start(arjun, c, null);

        // D. Refrigerator not cooling - diagnosed, waiting for quotations.
        Long fridge = device(diya, "Whirlpool", "IF INV CNV 278 ELT", "Kitchen fridge", 2021);
        repair(diya, fridge, "Fridge not cooling", "The fridge compartment is warm although the freezer still works.",
                Set.of("NOT_COOLING"), hebbal);

        // E. Dell laptop not booting - completed, 4 stars.
        Long dell = device(diya, "Dell", "Inspiron 15 3520", "Work laptop", 2022);
        Long e = repair(diya, dell, "Laptop stuck on boot screen",
                "Shows 'No bootable device' after a Windows update. Very slow before that.",
                Set.of("NOT_BOOTING", "SLOW_PERFORMANCE"), hebbal);
        Long eq = quote(ravi, e, 900, "SSD-NVME-512", 1, 180, "Replace failing SSD and reinstall Windows.");
        repairs.acceptEstimate(diya, e, eq);
        repairs.start(ravi, e, null);
        repairs.complete(ravi, e, "New SSD installed, data recovered from old drive");
        repairs.review(diya, e, new ReviewCreate(4, "Good work, took a day longer than promised."));

        // F. Samsung TV no picture - completed, 4 stars.
        Long tv = device(aarav, "Samsung", "Crystal 4K UA43CUE60", "Living room TV", 2023);
        Long f = repair(aarav, tv, "Sound but no picture", "TV has sound but the screen stays black; a torch shows a faint image.",
                Set.of("SOUND_NO_PICTURE"), btm);
        Long fq = quote(imran, f, 1200, "LED-43-9x2", 1, 90, "Backlight strip replacement.");
        repairs.acceptEstimate(aarav, f, fq);
        repairs.start(imran, f, null);
        repairs.complete(imran, f, "All backlight strips replaced");
        repairs.review(aarav, f, new ReviewCreate(4, "Fixed at home, fair price."));

        log.info("Demo data loaded: 6 technicians, 2 customers, 6 repair requests (logins in README)");
    }

    private AuthPrincipal tech(String name, String email, String business, String city, double lat, double lng,
                               int years, int rate, Set<DeviceCategory> cats, Set<RepairCategory> skills,
                               boolean verified) {
        AuthResponse r = auth.register(new RegisterRequest(name, email, TECH_PASSWORD, "9800000000",
                Role.TECHNICIAN, business, city + ", Bengaluru", lat, lng, skills, cats, years, BigDecimal.valueOf(rate)));
        technicians.setVerified(r.user().technicianId(), verified);
        return new AuthPrincipal(r.user().id(), email, Role.TECHNICIAN.name(), 0);
    }

    private AuthPrincipal customer(String name, String email) {
        AuthResponse r = auth.register(new RegisterRequest(name, email, CUSTOMER_PASSWORD, "9900000000",
                Role.CUSTOMER, null, null, null, null, null, null, null, null));
        return new AuthPrincipal(r.user().id(), email, Role.CUSTOMER.name(), 0);
    }

    private Long device(AuthPrincipal owner, String brand, String model, String nickname, int year) {
        Long modelId = models.findByBrandIgnoreCaseAndModelNameIgnoreCase(brand, model).orElseThrow().getId();
        return devices.add(owner.userId(), new DeviceCreate(modelId, nickname, null, year)).id();
    }

    private Long repair(AuthPrincipal customer, Long deviceId, String title, String description, Set<String> symptoms,
                        double[] loc) {
        return repairs.create(customer, new RepairCreate(deviceId, title, description, symptoms, loc[0], loc[1]))
                .summary().id();
    }

    private Long quote(AuthPrincipal tech, Long repairId, int labour, String partNumber, int days, int warranty,
                       String notes) {
        Long partId = partNumber == null ? null : parts.findByPartNumber(partNumber).orElseThrow().getId();
        return repairs.submitEstimate(tech, repairId,
                new EstimateCreate(BigDecimal.valueOf(labour), partId, null, days, warranty, notes)).id();
    }

}
