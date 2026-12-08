package com.repairloop.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.repairloop.common.ApiException;
import com.repairloop.config.AppProperties;
import com.repairloop.domain.AssignmentStatus;
import com.repairloop.domain.Device;
import com.repairloop.domain.DiagnosisResult;
import com.repairloop.domain.EstimateStatus;
import com.repairloop.domain.Part;
import com.repairloop.domain.RepairEstimate;
import com.repairloop.domain.RepairRequest;
import com.repairloop.domain.RepairStatus;
import com.repairloop.domain.Review;
import com.repairloop.domain.Role;
import com.repairloop.domain.Technician;
import com.repairloop.domain.TechnicianAssignment;
import com.repairloop.domain.User;
import com.repairloop.repository.DiagnosisResultRepository;
import com.repairloop.repository.RepairEstimateRepository;
import com.repairloop.repository.RepairRequestRepository;
import com.repairloop.repository.RepairTrackingRepository;
import com.repairloop.repository.ReviewRepository;
import com.repairloop.repository.TechnicianAssignmentRepository;
import com.repairloop.repository.TechnicianRepository;
import com.repairloop.repository.UserRepository;
import com.repairloop.security.AuthPrincipal;
import com.repairloop.service.engine.DiagnosisEngine.Finding;
import com.repairloop.web.dto.CatalogDtos.DiagnosisFindingDto;
import com.repairloop.web.dto.PartDtos.CompatiblePartDto;
import com.repairloop.web.dto.RepairDtos.AssignRequest;
import com.repairloop.web.dto.RepairDtos.CostEstimateDto;
import com.repairloop.web.dto.RepairDtos.EstimateDto;
import com.repairloop.web.dto.RepairDtos.QuotationCreate;
import com.repairloop.web.dto.RepairDtos.RepairCreate;
import com.repairloop.web.dto.RepairDtos.RepairDetailDto;
import com.repairloop.web.dto.RepairDtos.RepairSummaryDto;
import com.repairloop.web.dto.RepairDtos.ReviewCreate;
import com.repairloop.web.dto.TechnicianDtos.RecommendationDto;
import com.repairloop.web.dto.TechnicianDtos.ReviewDto;

/**
 * Repair requests through the six tracked stages:
 * Request Submitted → Technician Assigned → Device Inspection → Quotation Provided
 * → Repair in Progress → Repair Completed.
 */
@Service
@Transactional
public class RepairService {

    static final int MAX_IMAGES = 5;
    static final Set<RepairStatus> NOT_FINISHED = EnumSet.complementOf(
            EnumSet.of(RepairStatus.COMPLETED, RepairStatus.CANCELLED));
    /** A technician who declined, or whose quotation was rejected, is not assigned the same request again. */
    static final Set<AssignmentStatus> ENDED_BADLY = EnumSet.of(AssignmentStatus.DECLINED, AssignmentStatus.RELEASED);

    private final RepairRequestRepository repairs;
    private final RepairEstimateRepository estimates;
    private final RepairTrackingRepository tracking;
    private final TechnicianAssignmentRepository assignments;
    private final DiagnosisResultRepository diagnosisResults;
    private final ReviewRepository reviews;
    private final UserRepository users;
    private final TechnicianRepository technicianRepo;
    private final DeviceService devices;
    private final DiagnosisService diagnosis;
    private final TechnicianService technicians;
    private final PartService parts;
    private final CostEstimateService costs;
    private final RepairLifecycleService lifecycle;
    private final FileStorageService files;
    private final ApplicationEventPublisher events;
    private final AppProperties props;

    public RepairService(RepairRequestRepository repairs, RepairEstimateRepository estimates,
                         RepairTrackingRepository tracking, TechnicianAssignmentRepository assignments,
                         DiagnosisResultRepository diagnosisResults, ReviewRepository reviews, UserRepository users,
                         TechnicianRepository technicianRepo, DeviceService devices, DiagnosisService diagnosis,
                         TechnicianService technicians, PartService parts, CostEstimateService costs,
                         RepairLifecycleService lifecycle, FileStorageService files,
                         ApplicationEventPublisher events, AppProperties props) {
        this.repairs = repairs;
        this.estimates = estimates;
        this.tracking = tracking;
        this.assignments = assignments;
        this.diagnosisResults = diagnosisResults;
        this.reviews = reviews;
        this.users = users;
        this.technicianRepo = technicianRepo;
        this.devices = devices;
        this.diagnosis = diagnosis;
        this.technicians = technicians;
        this.parts = parts;
        this.costs = costs;
        this.lifecycle = lifecycle;
        this.files = files;
        this.events = events;
        this.props = props;
    }

    // ---------- 1. Request Submitted ----------

    /**
     * Creates the request, stores the rule-based diagnosis and the cost estimate, and,
     * if asked, assigns the best-ranked available technician straight away.
     */
    public RepairDetailDto create(AuthPrincipal me, RepairCreate in) {
        Device device = devices.owned(me.userId(), in.deviceId());
        if (repairs.existsByDeviceIdAndStatusIn(device.getId(), NOT_FINISHED)) {
            throw ApiException.conflict("This device already has an open repair request");
        }
        User customer = users.getReferenceById(me.userId());
        RepairRequest r = new RepairRequest();
        r.setCustomer(customer);
        r.setDevice(device);
        r.setTitle(in.title().trim());
        r.setDescription(in.description().trim());
        r.setSymptoms(in.symptoms() == null ? new LinkedHashSet<>() : new LinkedHashSet<>(in.symptoms()));
        r.setLatitude(in.latitude());
        r.setLongitude(in.longitude());

        List<Finding> findings = diagnosis.diagnose(r);
        Finding top = findings.get(0);
        r.setPrimaryCategory(top.category());
        r.setDiagnosisConfidence(top.confidence());

        CostEstimateDto est = costs.estimate(device.getDeviceModel(), top.category(), in.partId());
        r.setEstimatedPart(est.partId() == null ? null : parts.find(est.partId()));
        r.setEstimatedPartsCost(est.partsCost());
        r.setEstimatedLabourCost(est.labourCost());
        r.setEstimatedAdditionalCost(est.additionalCost());
        r.setEstimatedTotalCost(est.total());
        repairs.save(r);

        for (int i = 0; i < findings.size(); i++) {
            Finding f = findings.get(i);
            DiagnosisResult d = new DiagnosisResult();
            d.setRepairRequest(r);
            d.setRankNo(i + 1);
            d.setRepairCategory(f.category());
            d.setConfidence(f.confidence());
            d.setScore(f.score());
            String evidence = String.join(" | ", f.evidence());
            d.setEvidence(evidence.length() > 1000 ? evidence.substring(0, 1000) : evidence);
            diagnosisResults.save(d);
        }
        lifecycle.recordCreated(r, customer, "Repair request submitted. Rule-based diagnosis: "
                + top.category().getLabel() + " (" + top.confidence() + "% confidence). Estimated cost ₹"
                + est.total().toPlainString() + ".");

        if (Boolean.TRUE.equals(in.autoAssign())) {
            autoAssign(r);
        }
        return detail(me, r.getId());
    }

    public RepairDetailDto addImages(AuthPrincipal me, Long id, List<MultipartFile> uploads) {
        RepairRequest r = find(id);
        requireOwner(me, r);
        if (r.getStatus().isTerminal()) {
            throw ApiException.conflict("Images cannot be added to a closed repair");
        }
        if (r.getImages().size() + uploads.size() > MAX_IMAGES) {
            throw ApiException.badRequest("A repair request can have at most " + MAX_IMAGES + " images");
        }
        for (MultipartFile f : uploads) {
            r.getImages().add(files.storeImage(f));
        }
        return detail(me, id);
    }

    @Transactional(readOnly = true)
    public List<RepairSummaryDto> mine(Long customerId) {
        return repairs.findByCustomerIdOrderByCreatedAtDesc(customerId).stream().map(this::summary).toList();
    }

    @Transactional(readOnly = true)
    public List<RecommendationDto> recommendations(AuthPrincipal me, Long id, int limit) {
        RepairRequest r = find(id);
        requireCanView(me, r);
        return technicians.recommend(r, limit);
    }

    // ---------- 2. Technician Assigned ----------

    /** The customer (or an admin) picks a technician, usually from the ranked recommendations. */
    public RepairDetailDto assign(AuthPrincipal me, Long id, AssignRequest in) {
        RepairRequest r = find(id);
        if (!me.isAdmin()) {
            requireOwner(me, r);
        }
        Technician t = technicians.find(in.technicianId());
        doAssign(r, t, users.getReferenceById(me.userId()), in.note());
        return detail(me, id);
    }

    /** Assigns the best-ranked technician who can take the job; returns false if nobody can. */
    public boolean autoAssign(RepairRequest r) {
        for (RecommendationDto rec : technicians.recommend(r, 20)) {
            Technician t = technicians.find(rec.technician().id());
            if (canTake(r, t)) {
                doAssign(r, t, null, "Assigned automatically to the best-ranked available technician");
                return true;
            }
        }
        return false;
    }

    private boolean canTake(RepairRequest r, Technician t) {
        return t.isAvailable() && t.getUser().isEnabled()
                && t.getDeviceCategories().contains(r.getDevice().getDeviceModel().getCategory())
                && technicians.activeJobs(t.getId()) < t.getMaxActiveJobs()
                && !assignments.existsByRepairRequestIdAndTechnicianIdAndStatusIn(r.getId(), t.getId(), ENDED_BADLY);
    }

    private void doAssign(RepairRequest r, Technician t, User by, String note) {
        if (r.getStatus() != RepairStatus.SUBMITTED) {
            throw ApiException.conflict("A technician can only be assigned while the request is waiting for one");
        }
        if (!t.isAvailable() || !t.getUser().isEnabled()) {
            throw ApiException.conflict(t.getBusinessName() + " is not taking new jobs right now");
        }
        if (!t.getDeviceCategories().contains(r.getDevice().getDeviceModel().getCategory())) {
            throw ApiException.badRequest(t.getBusinessName() + " does not repair "
                    + r.getDevice().getDeviceModel().getCategory().getLabel().toLowerCase() + "s");
        }
        if (technicians.activeJobs(t.getId()) >= t.getMaxActiveJobs()) {
            throw ApiException.conflict(t.getBusinessName() + " has no free job slots");
        }
        if (assignments.existsByRepairRequestIdAndTechnicianIdAndStatusIn(r.getId(), t.getId(), ENDED_BADLY)) {
            throw ApiException.conflict(t.getBusinessName() + " already declined or was released from this request");
        }
        RecommendationDto rec = technicians.recommend(r, 50).stream()
                .filter(x -> x.technician().id().equals(t.getId())).findFirst().orElse(null);
        TechnicianAssignment a = new TechnicianAssignment();
        a.setRepairRequest(r);
        a.setTechnician(t);
        a.setAssignedBy(by);
        a.setMatchScore(rec == null ? null : rec.score());
        a.setEstimatedCost(rec == null ? null : rec.estimatedCost());
        a.setNote(note);
        assignments.save(a);
        r.setAssignedTechnician(t);
        lifecycle.transition(r, RepairStatus.TECHNICIAN_ASSIGNED, by, "Assigned to " + t.getBusinessName()
                + (rec == null ? "" : " (match score " + Math.round(rec.score()) + "/100, estimated ₹"
                + rec.estimatedCost().toPlainString() + ")"));
        events.publishEvent(new RepairEvents.TechnicianAssigned(r.getId(), t.getId()));
    }

    /** The assigned technician turns the job down; the request goes back to waiting for a technician. */
    public RepairDetailDto decline(AuthPrincipal me, Long id, String note) {
        RepairRequest r = assignedTo(me, id);
        if (r.getStatus() != RepairStatus.TECHNICIAN_ASSIGNED) {
            throw ApiException.conflict("A job can only be declined before inspection starts");
        }
        endAssignment(r, AssignmentStatus.DECLINED, note);
        String who = r.getAssignedTechnician().getBusinessName();
        r.setAssignedTechnician(null);
        lifecycle.transition(r, RepairStatus.SUBMITTED, users.getReferenceById(me.userId()),
                who + " declined the job" + (blank(note) ? "" : ": " + note) + ". Choose another technician.");
        return detail(me, id);
    }

    // ---------- 3. Device Inspection ----------

    public RepairDetailDto startInspection(AuthPrincipal me, Long id, String note) {
        RepairRequest r = assignedTo(me, id);
        lifecycle.transition(r, RepairStatus.INSPECTION, users.getReferenceById(me.userId()),
                blank(note) ? "Device received; inspection started" : note);
        return detail(me, id);
    }

    // ---------- 4. Quotation Provided ----------

    /** After inspecting, the technician sends the final quotation: parts + labour + additional charges. */
    public EstimateDto submitQuotation(AuthPrincipal me, Long id, QuotationCreate in) {
        RepairRequest r = assignedTo(me, id);
        if (r.getStatus() != RepairStatus.INSPECTION) {
            throw ApiException.conflict("Inspect the device before sending a quotation");
        }
        Technician tech = r.getAssignedTechnician();
        if (estimates.existsByRepairRequestIdAndTechnicianId(id, tech.getId())) {
            throw ApiException.conflict("You have already sent a quotation for this repair");
        }
        Part part = null;
        BigDecimal partsCost = in.partsCost() == null ? BigDecimal.ZERO : in.partsCost();
        if (in.partId() != null) {
            CompatiblePartDto fit = parts.fitment(r.getDevice().getDeviceModel().getId(), in.partId())
                    .orElseThrow(() -> ApiException.badRequest("The selected part is not compatible with this device"));
            part = parts.find(fit.part().id());
            if (in.partsCost() == null) {
                partsCost = part.getPrice();
            }
        }
        BigDecimal additional = in.additionalCharges() == null ? BigDecimal.ZERO : in.additionalCharges();
        RepairEstimate q = new RepairEstimate();
        q.setRepairRequest(r);
        q.setTechnician(tech);
        q.setPart(part);
        q.setInspectionFindings(in.inspectionFindings().trim());
        q.setLabourCost(in.labourCost());
        q.setPartsCost(partsCost);
        q.setAdditionalCharges(additional);
        q.setAdditionalChargesNote(in.additionalChargesNote());
        q.setTotalCost(in.labourCost().add(partsCost).add(additional));
        q.setEstimatedDays(in.estimatedDays());
        q.setWarrantyDays(in.warrantyDays());
        q.setNotes(in.notes());
        q.setValidUntil(LocalDateTime.now().plusDays(props.estimates().validityDays()));
        estimates.save(q);
        var cmp = costs.compare(r, q);
        lifecycle.transition(r, RepairStatus.QUOTATION_PROVIDED, users.getReferenceById(me.userId()),
                "Quotation ₹" + q.getTotalCost().toPlainString()
                        + (cmp == null ? "" : " (platform estimate ₹" + cmp.estimated().toPlainString() + ", "
                        + (cmp.differencePct() >= 0 ? "+" : "") + cmp.differencePct() + "%)"));
        events.publishEvent(new RepairEvents.QuotationSubmitted(q.getId()));
        return DtoMapper.estimate(q);
    }

    // ---------- 5. Repair in Progress ----------

    /** The customer approves the quotation, which starts the repair. */
    public RepairDetailDto approveQuotation(AuthPrincipal me, Long id) {
        RepairRequest r = find(id);
        requireOwner(me, r);
        if (r.getStatus() != RepairStatus.QUOTATION_PROVIDED) {
            throw ApiException.conflict("There is no quotation waiting for approval");
        }
        RepairEstimate q = pendingQuotation(r);
        q.setStatus(EstimateStatus.ACCEPTED);
        r.setAcceptedEstimate(q);
        lifecycle.transition(r, RepairStatus.IN_PROGRESS, users.getReferenceById(me.userId()),
                "Customer approved the quotation of ₹" + q.getTotalCost().toPlainString() + "; repair started");
        return detail(me, id);
    }

    /** The customer rejects the quotation; the technician is released and another one can be chosen. */
    public RepairDetailDto rejectQuotation(AuthPrincipal me, Long id, String note) {
        RepairRequest r = find(id);
        requireOwner(me, r);
        if (r.getStatus() != RepairStatus.QUOTATION_PROVIDED) {
            throw ApiException.conflict("There is no quotation waiting for approval");
        }
        RepairEstimate q = pendingQuotation(r);
        q.setStatus(EstimateStatus.REJECTED);
        Technician t = r.getAssignedTechnician();
        endAssignment(r, AssignmentStatus.RELEASED, note);
        r.setAssignedTechnician(null);
        lifecycle.transition(r, RepairStatus.SUBMITTED, users.getReferenceById(me.userId()),
                "Quotation from " + t.getBusinessName() + " rejected" + (blank(note) ? "" : ": " + note)
                        + ". Choose another technician.");
        events.publishEvent(new RepairEvents.Notice(t.getUser().getId(), "Quotation rejected",
                "The customer rejected your quotation for \"" + r.getTitle() + "\""
                        + (blank(note) ? "" : ": " + note), "/technician"));
        return detail(me, id);
    }

    // ---------- 6. Repair Completed ----------

    public RepairDetailDto complete(AuthPrincipal me, Long id, String note) {
        RepairRequest r = assignedTo(me, id);
        lifecycle.transition(r, RepairStatus.COMPLETED, users.getReferenceById(me.userId()),
                blank(note) ? "Repair completed" : note);
        r.setCompletedAt(LocalDateTime.now());
        endAssignment(r, AssignmentStatus.COMPLETED, null);
        Technician t = r.getAssignedTechnician();
        t.setCompletedJobs(t.getCompletedJobs() + 1);
        RepairEstimate accepted = r.getAcceptedEstimate();
        if (accepted != null && accepted.getPart() != null) {
            parts.confirmFitmentFromRepair(r.getDevice().getDeviceModel(), accepted.getPart());
        }
        return detail(me, id);
    }

    public ReviewDto review(AuthPrincipal me, Long id, ReviewCreate in) {
        RepairRequest r = find(id);
        requireOwner(me, r);
        if (r.getStatus() != RepairStatus.COMPLETED) {
            throw ApiException.conflict("You can review a repair after it is completed");
        }
        if (reviews.findByRepairRequestId(id).isPresent()) {
            throw ApiException.conflict("This repair has already been reviewed");
        }
        Review review = new Review();
        review.setRepairRequest(r);
        review.setCustomer(r.getCustomer());
        review.setTechnician(r.getAssignedTechnician());
        review.setRating(in.rating());
        review.setComment(in.comment());
        reviews.saveAndFlush(review);
        technicians.refreshRating(r.getAssignedTechnician());
        return DtoMapper.review(review);
    }

    public RepairDetailDto cancel(AuthPrincipal me, Long id, String note) {
        RepairRequest r = find(id);
        if (!me.isAdmin()) {
            requireOwner(me, r);
        }
        lifecycle.transition(r, RepairStatus.CANCELLED, users.getReferenceById(me.userId()),
                blank(note) ? "Cancelled" : note);
        estimates.findByRepairRequestIdOrderByCreatedAtAsc(id).stream()
                .filter(e -> e.getStatus() == EstimateStatus.PENDING)
                .forEach(e -> e.setStatus(EstimateStatus.REJECTED));
        if (r.getAssignedTechnician() != null) {
            Technician t = r.getAssignedTechnician();
            endAssignment(r, AssignmentStatus.CANCELLED, note);
            events.publishEvent(new RepairEvents.Notice(t.getUser().getId(), "Repair cancelled",
                    "\"" + r.getTitle() + "\" was cancelled" + (blank(note) ? "" : ": " + note), "/technician"));
        }
        return detail(me, id);
    }

    // ---------- technician workspace ----------

    @Transactional(readOnly = true)
    public List<RepairSummaryDto> assigned(Long userId) {
        Technician t = technicians.byUser(userId);
        return repairs.findByAssignedTechnicianIdOrderByUpdatedAtDesc(t.getId()).stream().map(this::summary).toList();
    }

    @Transactional(readOnly = true)
    public List<EstimateDto> myQuotations(Long userId) {
        Technician t = technicians.byUser(userId);
        return estimates.findByTechnicianIdOrderByCreatedAtDesc(t.getId()).stream().map(DtoMapper::estimate).toList();
    }

    // ---------- shared ----------

    @Transactional(readOnly = true)
    public List<RepairSummaryDto> all() {
        return repairs.findAllByOrderByCreatedAtDesc().stream().map(this::summary).toList();
    }

    @Transactional(readOnly = true)
    public RepairDetailDto detail(AuthPrincipal me, Long id) {
        RepairRequest r = find(id);
        requireCanView(me, r);
        List<RepairEstimate> quotes = estimates.findByRepairRequestIdOrderByCreatedAtAsc(id);
        ReviewDto review = reviews.findByRepairRequestId(id).map(DtoMapper::review).orElse(null);
        List<DiagnosisResult> stored = diagnosisResults.findByRepairRequestIdOrderByRankNo(id);
        List<DiagnosisFindingDto> findings = stored.isEmpty() ? DtoMapper.findings(diagnosis.diagnose(r))
                : DtoMapper.storedFindings(stored);
        RepairEstimate current = currentQuotation(quotes);
        return new RepairDetailDto(summary(r, quotes), r.getDescription(), Set.copyOf(r.getSymptoms()),
                List.copyOf(r.getImages()), DtoMapper.device(r.getDevice()), r.getLatitude(), r.getLongitude(),
                r.getDiagnosisConfidence(), findings, storedEstimate(r), costs.compare(r, current),
                tracking.findByRepairRequestIdOrderByCreatedAtAscIdAsc(id).stream().map(DtoMapper::tracking).toList(),
                quotes.stream().map(DtoMapper::estimate).toList(),
                assignments.findByRepairRequestIdOrderByCreatedAtAscIdAsc(id).stream().map(DtoMapper::assignment)
                        .toList(),
                review, allowedActions(me, r, review != null));
    }

    public RepairRequest find(Long id) {
        return repairs.findById(id).orElseThrow(() -> ApiException.notFound("Repair request", id));
    }

    public void requireCanView(AuthPrincipal me, RepairRequest r) {
        if (me.isAdmin() || r.getCustomer().getId().equals(me.userId())) {
            return;
        }
        if (me.is(Role.TECHNICIAN)) {
            Technician t = technicianRepo.findByUserId(me.userId()).orElse(null);
            if (t != null && assignments.existsByRepairRequestIdAndTechnicianIdAndStatusIn(r.getId(), t.getId(),
                    EnumSet.allOf(AssignmentStatus.class))) {
                return;
            }
        }
        throw ApiException.forbidden("You cannot view this repair request");
    }

    /** The stored platform estimate, shown with its line items. */
    private CostEstimateDto storedEstimate(RepairRequest r) {
        if (r.getEstimatedTotalCost() == null) {
            return null;
        }
        CostEstimateDto fresh = costs.stored(r);
        // Prices may have changed since submission: report the amounts that were stored.
        return new CostEstimateDto(fresh.repairCategory(), fresh.repairLabel(),
                r.getEstimatedPart() == null ? null : r.getEstimatedPart().getId(),
                r.getEstimatedPart() == null ? null : r.getEstimatedPart().getName(), r.getEstimatedPartsCost(),
                r.getEstimatedLabourCost(), r.getEstimatedAdditionalCost(), r.getEstimatedTotalCost(), fresh.low(),
                fresh.high(), fresh.labourHours(), fresh.lines(), fresh.rateSource());
    }

    private static RepairEstimate currentQuotation(List<RepairEstimate> quotes) {
        return quotes.stream().filter(q -> q.getStatus() == EstimateStatus.ACCEPTED).findFirst()
                .or(() -> quotes.stream().filter(q -> q.getStatus() == EstimateStatus.PENDING)
                        .max(Comparator.comparing(RepairEstimate::getCreatedAt)))
                .orElse(null);
    }

    private RepairEstimate pendingQuotation(RepairRequest r) {
        return estimates.findByRepairRequestIdOrderByCreatedAtAsc(r.getId()).stream()
                .filter(q -> q.getStatus() == EstimateStatus.PENDING).reduce((a, b) -> b)
                .orElseThrow(() -> ApiException.conflict("There is no pending quotation"));
    }

    private void endAssignment(RepairRequest r, AssignmentStatus outcome, String note) {
        assignments.findFirstByRepairRequestIdAndStatus(r.getId(), AssignmentStatus.ACTIVE)
                .ifPresent(a -> a.end(outcome, note));
    }

    private RepairSummaryDto summary(RepairRequest r) {
        return summary(r, estimates.findByRepairRequestIdOrderByCreatedAtAsc(r.getId()));
    }

    private static RepairSummaryDto summary(RepairRequest r, List<RepairEstimate> quotes) {
        RepairEstimate current = currentQuotation(quotes);
        return DtoMapper.summary(r, current == null ? null : current.getTotalCost());
    }

    private void requireOwner(AuthPrincipal me, RepairRequest r) {
        if (!r.getCustomer().getId().equals(me.userId())) {
            throw ApiException.forbidden("Only the customer who created this repair can do that");
        }
    }

    private RepairRequest assignedTo(AuthPrincipal me, Long id) {
        RepairRequest r = find(id);
        Technician t = technicians.byUser(me.userId());
        if (r.getAssignedTechnician() == null || !r.getAssignedTechnician().getId().equals(t.getId())) {
            throw ApiException.forbidden("This repair is not assigned to you");
        }
        return r;
    }

    private List<String> allowedActions(AuthPrincipal me, RepairRequest r, boolean reviewed) {
        List<String> a = new ArrayList<>();
        RepairStatus s = r.getStatus();
        boolean owner = r.getCustomer().getId().equals(me.userId());
        if ((owner || me.isAdmin()) && s.canTransitionTo(RepairStatus.CANCELLED)) {
            a.add("CANCEL");
        }
        if ((owner || me.isAdmin()) && s == RepairStatus.SUBMITTED) {
            a.add("ASSIGN");
        }
        if (owner) {
            if (s == RepairStatus.QUOTATION_PROVIDED) {
                a.add("APPROVE_QUOTATION");
                a.add("REJECT_QUOTATION");
            }
            if (s == RepairStatus.COMPLETED && !reviewed) {
                a.add("REVIEW");
            }
            if (!s.isTerminal() && r.getImages().size() < MAX_IMAGES) {
                a.add("UPLOAD_IMAGES");
            }
        }
        if (me.is(Role.TECHNICIAN) && r.getAssignedTechnician() != null) {
            Technician t = technicianRepo.findByUserId(me.userId()).orElse(null);
            if (t != null && r.getAssignedTechnician().getId().equals(t.getId())) {
                switch (s) {
                    case TECHNICIAN_ASSIGNED -> {
                        a.add("START_INSPECTION");
                        a.add("DECLINE");
                    }
                    case INSPECTION -> a.add("SEND_QUOTATION");
                    case IN_PROGRESS -> a.add("COMPLETE");
                    default -> { }
                }
            }
        }
        return a;
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
