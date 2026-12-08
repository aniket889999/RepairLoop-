package com.repairloop.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.repairloop.common.ApiException;
import com.repairloop.config.AppProperties;
import com.repairloop.domain.DeviceCategory;
import com.repairloop.domain.DeviceModel;
import com.repairloop.domain.DiagnosisResult;
import com.repairloop.domain.RepairCategory;
import com.repairloop.domain.RepairRequest;
import com.repairloop.domain.RepairStatus;
import com.repairloop.domain.Review;
import com.repairloop.domain.Technician;
import com.repairloop.repository.DiagnosisResultRepository;
import com.repairloop.repository.RepairRequestRepository;
import com.repairloop.repository.ReviewRepository;
import com.repairloop.repository.TechnicianRepository;
import com.repairloop.service.engine.TechnicianScorer;
import com.repairloop.service.engine.TechnicianScorer.Candidate;
import com.repairloop.service.engine.TechnicianScorer.Need;
import com.repairloop.service.engine.TechnicianScorer.Ranked;
import com.repairloop.web.dto.CatalogDtos.DiagnosisFindingDto;
import com.repairloop.web.dto.TechnicianDtos.RecommendationDto;
import com.repairloop.web.dto.TechnicianDtos.TechnicianDto;
import com.repairloop.web.dto.TechnicianDtos.TechnicianProfileDto;
import com.repairloop.web.dto.TechnicianDtos.TechnicianUpdate;

/** Module 4: technician profiles and the smart recommendation algorithm. */
@Service
@Transactional(readOnly = true)
public class TechnicianService {

    /** Stages in which a job counts toward a technician's workload. */
    public static final Set<RepairStatus> ACTIVE = EnumSet.of(RepairStatus.TECHNICIAN_ASSIGNED,
            RepairStatus.INSPECTION, RepairStatus.QUOTATION_PROVIDED, RepairStatus.IN_PROGRESS);
    static final int MIN_CONFIDENCE_FOR_SKILL = 20;

    private final TechnicianRepository technicians;
    private final RepairRequestRepository repairs;
    private final ReviewRepository reviews;
    private final DiagnosisService diagnosis;
    private final DiagnosisResultRepository diagnosisResults;
    private final CostEstimateService costs;
    private final TechnicianScorer scorer;

    public TechnicianService(TechnicianRepository technicians, RepairRequestRepository repairs,
                             ReviewRepository reviews, DiagnosisService diagnosis,
                             DiagnosisResultRepository diagnosisResults, CostEstimateService costs,
                             AppProperties props) {
        this.technicians = technicians;
        this.repairs = repairs;
        this.reviews = reviews;
        this.diagnosis = diagnosis;
        this.diagnosisResults = diagnosisResults;
        this.costs = costs;
        AppProperties.Ranking r = props.ranking();
        this.scorer = new TechnicianScorer(new TechnicianScorer.Weights(r.ratingWeight(), r.expertiseWeight(),
                r.costWeight(), r.availabilityWeight(), r.experienceWeight(), r.distanceWeight(),
                r.distanceDecayKm()));
    }

    /** Current number of open jobs per technician. */
    public int activeJobs(Long technicianId) {
        return activeJobCounts().getOrDefault(technicianId, 0L).intValue();
    }

    public List<TechnicianDto> list(DeviceCategory deviceCategory, RepairCategory skill) {
        return technicians.findAllActive().stream()
                .filter(t -> deviceCategory == null || t.getDeviceCategories().contains(deviceCategory))
                .filter(t -> skill == null || t.getSkills().contains(skill))
                .sorted((a, b) -> Double.compare(b.getAvgRating(), a.getAvgRating()))
                .map(DtoMapper::technician).toList();
    }

    public TechnicianProfileDto profile(Long id) {
        Technician t = find(id);
        return new TechnicianProfileDto(DtoMapper.technician(t),
                reviews.findByTechnicianIdOrderByCreatedAtDesc(id).stream().map(DtoMapper::review).toList());
    }

    public Technician byUser(Long userId) {
        return technicians.findByUserId(userId)
                .orElseThrow(() -> ApiException.forbidden("No technician profile for this account"));
    }

    public TechnicianDto me(Long userId) {
        return DtoMapper.technician(byUser(userId));
    }

    @Transactional
    public TechnicianDto update(Long userId, TechnicianUpdate in) {
        Technician t = byUser(userId);
        t.setBusinessName(in.businessName().trim());
        t.setBio(in.bio());
        t.setCity(in.city());
        t.setLatitude(in.latitude());
        t.setLongitude(in.longitude());
        t.setYearsExperience(in.yearsExperience());
        t.setLabourRate(in.labourRate());
        t.setAvailable(in.available());
        t.setMaxActiveJobs(in.maxActiveJobs());
        t.setSkills(in.skills() == null || in.skills().isEmpty() ? EnumSet.noneOf(RepairCategory.class)
                : EnumSet.copyOf(in.skills()));
        t.setDeviceCategories(in.deviceCategories() == null || in.deviceCategories().isEmpty()
                ? EnumSet.noneOf(DeviceCategory.class) : EnumSet.copyOf(in.deviceCategories()));
        return DtoMapper.technician(t);
    }

    @Transactional
    public TechnicianDto setVerified(Long id, boolean verified) {
        Technician t = find(id);
        t.setVerified(verified);
        return DtoMapper.technician(t);
    }

    public Technician find(Long id) {
        return technicians.findById(id).orElseThrow(() -> ApiException.notFound("Technician", id));
    }

    /** Recomputes the technician's average from all reviews (source of truth). */
    @Transactional
    public void refreshRating(Technician t) {
        List<Review> all = reviews.findByTechnicianId(t.getId());
        t.setRatingCount(all.size());
        t.setAvgRating(all.stream().mapToInt(Review::getRating).average().orElse(0));
    }

    // ---------- recommendation ----------

    /**
     * Ranks technicians for a repair request with the weighted scorer and explains each ranking.
     * Each technician's cost is their own estimated charge from the cost estimator.
     */
    public List<RecommendationDto> recommend(RepairRequest request, int limit) {
        DeviceModel model = request.getDevice().getDeviceModel();
        DeviceCategory deviceCategory = model.getCategory();
        List<DiagnosisFindingDto> findings = findingsOf(request);
        Set<RepairCategory> needed = new LinkedHashSet<>();
        findings.stream().filter(f -> f.confidence() >= MIN_CONFIDENCE_FOR_SKILL).forEach(f -> needed.add(f.category()));
        RepairCategory primary = findings.isEmpty() ? null : findings.get(0).category();
        Long partId = request.getEstimatedPart() == null ? null : request.getEstimatedPart().getId();

        List<Technician> pool = technicians.findAllActive().stream()
                .filter(t -> t.getDeviceCategories().contains(deviceCategory)).toList();
        if (pool.isEmpty()) {
            pool = technicians.findAllActive();
        }
        Map<Long, Long> active = activeJobCounts();
        Map<Long, Technician> byId = pool.stream().collect(Collectors.toMap(Technician::getId, Function.identity()));
        Map<Long, BigDecimal> charge = new HashMap<>();
        List<Candidate> candidates = new ArrayList<>();
        for (Technician t : pool) {
            BigDecimal cost = costs.forTechnician(model, primary, partId, t).total();
            charge.put(t.getId(), cost);
            candidates.add(toCandidate(t, cost, active));
        }
        List<Ranked> ranked = scorer.rank(new Need(deviceCategory, needed, request.getLatitude(),
                request.getLongitude()), candidates);
        BigDecimal cheapest = charge.values().stream().min(BigDecimal::compareTo).orElse(null);

        List<RecommendationDto> out = new ArrayList<>();
        for (int i = 0; i < ranked.size() && i < limit; i++) {
            Ranked r = ranked.get(i);
            Technician t = byId.get(r.technicianId());
            int jobs = active.getOrDefault(t.getId(), 0L).intValue();
            out.add(new RecommendationDto(i + 1, DtoMapper.technician(t), r.score(), r.breakdown(), r.distanceKm(),
                    charge.get(t.getId()), reasons(t, r, needed, deviceCategory, charge.get(t.getId()), cheapest, jobs),
                    jobs));
        }
        return out;
    }

    /** Plain-language reasons, strongest criterion first. */
    static List<String> reasons(Technician t, Ranked r, Set<RepairCategory> needed, DeviceCategory device,
                                BigDecimal charge, BigDecimal cheapest, int activeJobs) {
        Map<String, String> text = new LinkedHashMap<>();
        text.put("rating", t.getRatingCount() == 0 ? "New on RepairLoop, no reviews yet"
                : "Rated " + String.format("%.1f", t.getAvgRating()) + "★ from " + t.getRatingCount() + " review"
                        + (t.getRatingCount() == 1 ? "" : "s"));
        List<String> matched = needed.stream().filter(t.getSkills()::contains).map(RepairCategory::getLabel).toList();
        text.put("expertise", matched.isEmpty()
                ? (t.getDeviceCategories().contains(device) ? "Repairs " + device.getLabel().toLowerCase()
                        + "s, but does not list the diagnosed repair as a skill"
                        : "Does not list this device type")
                : "Skilled in " + String.join(", ", matched).toLowerCase() + " for " + device.getLabel().toLowerCase() + "s");
        if (charge != null && cheapest != null) {
            int above = cheapest.signum() == 0 ? 0
                    : (int) Math.round((charge.doubleValue() / cheapest.doubleValue() - 1) * 100);
            text.put("cost", "Estimated charge ₹" + charge.setScale(0, java.math.RoundingMode.HALF_UP).toPlainString()
                    + (above <= 0 ? ", the lowest of the technicians compared" : ", " + above + "% above the lowest"));
        }
        text.put("availability", !t.isAvailable() ? "Not taking new jobs right now"
                : "Available: " + activeJobs + " of " + t.getMaxActiveJobs() + " job slots in use");
        text.put("experience", t.getYearsExperience() + " years' experience, " + t.getCompletedJobs()
                + " completed repair" + (t.getCompletedJobs() == 1 ? "" : "s") + " on RepairLoop");
        if (r.distanceKm() != null) {
            text.put("distance", String.format("%.1f km from the repair location", r.distanceKm()));
        }
        List<String> out = new ArrayList<>();
        r.breakdown().entrySet().stream().sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .forEach(e -> {
                    String line = text.get(e.getKey());
                    if (line != null) {
                        out.add(line);
                    }
                });
        if (t.isVerified()) {
            out.add("Identity and skills verified by RepairLoop");
        }
        return out;
    }

    private List<DiagnosisFindingDto> findingsOf(RepairRequest request) {
        if (request.getId() != null) {
            List<DiagnosisResult> stored = diagnosisResults.findByRepairRequestIdOrderByRankNo(request.getId());
            if (!stored.isEmpty()) {
                return DtoMapper.storedFindings(stored);
            }
        }
        return DtoMapper.findings(diagnosis.diagnose(request));
    }

    private Map<Long, Long> activeJobCounts() {
        Map<Long, Long> m = new HashMap<>();
        for (Object[] row : repairs.countActiveJobsByTechnician(ACTIVE)) {
            m.put((Long) row[0], (Long) row[1]);
        }
        return m;
    }

    private static Candidate toCandidate(Technician t, BigDecimal cost, Map<Long, Long> active) {
        return new Candidate(t.getId(), t.getAvgRating(), t.getRatingCount(), t.getSkills(),
                t.getDeviceCategories(), t.getYearsExperience(), t.getCompletedJobs(), cost, t.isAvailable(),
                active.getOrDefault(t.getId(), 0L).intValue(), t.getMaxActiveJobs(), t.getLatitude(),
                t.getLongitude());
    }
}
