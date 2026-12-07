package com.repairloop.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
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
import com.repairloop.domain.EstimateStatus;
import com.repairloop.domain.RepairCategory;
import com.repairloop.domain.RepairEstimate;
import com.repairloop.domain.RepairRequest;
import com.repairloop.domain.RepairStatus;
import com.repairloop.domain.Review;
import com.repairloop.domain.Technician;
import com.repairloop.repository.RepairEstimateRepository;
import com.repairloop.repository.RepairRequestRepository;
import com.repairloop.repository.ReviewRepository;
import com.repairloop.repository.TechnicianRepository;
import com.repairloop.service.engine.DiagnosisEngine.Finding;
import com.repairloop.service.engine.TechnicianScorer;
import com.repairloop.service.engine.TechnicianScorer.Candidate;
import com.repairloop.service.engine.TechnicianScorer.Need;
import com.repairloop.service.engine.TechnicianScorer.Ranked;
import com.repairloop.web.dto.RepairDtos.OpenJobDto;
import com.repairloop.web.dto.TechnicianDtos.RecommendationDto;
import com.repairloop.web.dto.TechnicianDtos.TechnicianDto;
import com.repairloop.web.dto.TechnicianDtos.TechnicianProfileDto;
import com.repairloop.web.dto.TechnicianDtos.TechnicianUpdate;

/** Module 4: technician profiles and the smart recommendation algorithm. */
@Service
@Transactional(readOnly = true)
public class TechnicianService {

    static final Set<RepairStatus> ACTIVE = EnumSet.of(RepairStatus.ESTIMATE_APPROVED, RepairStatus.IN_PROGRESS);
    /** Assumed labour hours for a standard job when a technician has not quoted yet. */
    static final BigDecimal STANDARD_JOB_HOURS = BigDecimal.valueOf(2);
    static final int MIN_CONFIDENCE_FOR_SKILL = 20;

    private final TechnicianRepository technicians;
    private final RepairRequestRepository repairs;
    private final RepairEstimateRepository estimates;
    private final ReviewRepository reviews;
    private final DiagnosisService diagnosis;
    private final PartService parts;
    private final TechnicianScorer scorer;

    public TechnicianService(TechnicianRepository technicians, RepairRequestRepository repairs,
                             RepairEstimateRepository estimates, ReviewRepository reviews,
                             DiagnosisService diagnosis, PartService parts, AppProperties props) {
        this.technicians = technicians;
        this.repairs = repairs;
        this.estimates = estimates;
        this.reviews = reviews;
        this.diagnosis = diagnosis;
        this.parts = parts;
        AppProperties.Ranking r = props.ranking();
        this.scorer = new TechnicianScorer(new TechnicianScorer.Weights(r.ratingWeight(), r.expertiseWeight(),
                r.costWeight(), r.availabilityWeight(), r.distanceWeight(), r.distanceDecayKm()));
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

    public List<RecommendationDto> recommend(RepairRequest request, int limit) {
        List<Finding> findings = diagnosis.diagnose(request);
        DeviceCategory deviceCategory = request.getDevice().getDeviceModel().getCategory();
        Set<RepairCategory> needed = new LinkedHashSet<>();
        findings.stream().filter(f -> f.confidence() >= MIN_CONFIDENCE_FOR_SKILL).forEach(f -> needed.add(f.category()));

        List<Technician> pool = technicians.findAllActive().stream()
                .filter(t -> t.getDeviceCategories().contains(deviceCategory)).toList();
        if (pool.isEmpty()) {
            pool = technicians.findAllActive();
        }
        Map<Long, BigDecimal> quotes = estimates.findByRepairRequestIdOrderByTotalCostAsc(request.getId()).stream()
                .filter(e -> e.getStatus() == EstimateStatus.PENDING || e.getStatus() == EstimateStatus.ACCEPTED)
                .collect(Collectors.toMap(e -> e.getTechnician().getId(), RepairEstimate::getTotalCost, (a, b) -> a));
        BigDecimal typicalPart = findings.isEmpty() || !findings.get(0).category().isPartBased() ? BigDecimal.ZERO
                : parts.cheapestCompatiblePrice(request.getDevice().getDeviceModel().getId(), findings.get(0).category())
                        .orElse(BigDecimal.ZERO);
        Map<Long, Long> active = activeJobCounts();

        Map<Long, Technician> byId = pool.stream().collect(Collectors.toMap(Technician::getId, Function.identity()));
        Map<Long, BigDecimal> costBasis = new HashMap<>();
        List<Candidate> candidates = new ArrayList<>();
        for (Technician t : pool) {
            BigDecimal cost = quotes.getOrDefault(t.getId(),
                    t.getLabourRate().multiply(STANDARD_JOB_HOURS).add(typicalPart));
            costBasis.put(t.getId(), cost);
            candidates.add(toCandidate(t, cost, active));
        }
        List<Ranked> ranked = scorer.rank(new Need(deviceCategory, needed, request.getLatitude(),
                request.getLongitude()), candidates);

        List<RecommendationDto> out = new ArrayList<>();
        for (int i = 0; i < ranked.size() && i < limit; i++) {
            Ranked r = ranked.get(i);
            out.add(new RecommendationDto(i + 1, DtoMapper.technician(byId.get(r.technicianId())), r.score(),
                    r.breakdown(), r.distanceKm(), costBasis.get(r.technicianId()),
                    quotes.containsKey(r.technicianId())));
        }
        return out;
    }

    /** Open marketplace jobs for a technician, ranked by how well they fit this technician. */
    public List<OpenJobDto> openJobs(Long userId) {
        Technician me = byUser(userId);
        Map<Long, Long> active = activeJobCounts();
        List<OpenJobDto> jobs = new ArrayList<>();
        for (RepairRequest r : repairs.findByStatusInOrderByCreatedAtDesc(
                EnumSet.of(RepairStatus.DIAGNOSED, RepairStatus.ESTIMATE_PROVIDED))) {
            DeviceCategory dc = r.getDevice().getDeviceModel().getCategory();
            if (!me.getDeviceCategories().isEmpty() && !me.getDeviceCategories().contains(dc)) {
                continue;
            }
            Set<RepairCategory> needed = r.getPrimaryCategory() == null ? Set.of() : Set.of(r.getPrimaryCategory());
            Ranked score = scorer.rank(new Need(dc, needed, r.getLatitude(), r.getLongitude()),
                    List.of(toCandidate(me, me.getLabourRate(), active))).get(0);
            boolean quoted = estimates.existsByRepairRequestIdAndTechnicianId(r.getId(), me.getId());
            int count = estimates.findByRepairRequestIdOrderByTotalCostAsc(r.getId()).size();
            jobs.add(new OpenJobDto(DtoMapper.summary(r, count), r.getDescription(), Set.copyOf(r.getSymptoms()),
                    score.breakdown().getOrDefault("expertise", 0d) * 100, score.distanceKm(), quoted));
        }
        jobs.sort((a, b) -> Double.compare(b.matchScore(), a.matchScore()));
        return jobs;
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
                t.getDeviceCategories(), t.getYearsExperience(), cost, t.isAvailable(),
                active.getOrDefault(t.getId(), 0L).intValue(), t.getMaxActiveJobs(), t.getLatitude(),
                t.getLongitude());
    }
}
