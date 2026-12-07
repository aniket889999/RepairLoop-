package com.repairloop.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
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
import com.repairloop.domain.Device;
import com.repairloop.domain.EstimateStatus;
import com.repairloop.domain.Part;
import com.repairloop.domain.RepairEstimate;
import com.repairloop.domain.RepairRequest;
import com.repairloop.domain.RepairStatus;
import com.repairloop.domain.Review;
import com.repairloop.domain.Role;
import com.repairloop.domain.Technician;
import com.repairloop.domain.User;
import com.repairloop.repository.RepairEstimateRepository;
import com.repairloop.repository.RepairRequestRepository;
import com.repairloop.repository.RepairTrackingRepository;
import com.repairloop.repository.ReviewRepository;
import com.repairloop.repository.TechnicianRepository;
import com.repairloop.repository.UserRepository;
import com.repairloop.security.AuthPrincipal;
import com.repairloop.service.engine.DiagnosisEngine.Finding;
import com.repairloop.web.dto.RepairDtos.EstimateCreate;
import com.repairloop.web.dto.RepairDtos.EstimateDto;
import com.repairloop.web.dto.RepairDtos.RepairCreate;
import com.repairloop.web.dto.RepairDtos.RepairDetailDto;
import com.repairloop.web.dto.RepairDtos.RepairSummaryDto;
import com.repairloop.web.dto.RepairDtos.ReviewCreate;
import com.repairloop.web.dto.TechnicianDtos.RecommendationDto;
import com.repairloop.web.dto.TechnicianDtos.ReviewDto;

/** Modules 1, 4 and 5: repair requests, quotations, lifecycle actions and reviews. */
@Service
@Transactional
public class RepairService {

    static final int MAX_IMAGES = 5;
    static final Set<RepairStatus> NOT_FINISHED = EnumSet.complementOf(
            EnumSet.of(RepairStatus.COMPLETED, RepairStatus.CANCELLED));

    private final RepairRequestRepository repairs;
    private final RepairEstimateRepository estimates;
    private final RepairTrackingRepository tracking;
    private final ReviewRepository reviews;
    private final UserRepository users;
    private final TechnicianRepository technicianRepo;
    private final DeviceService devices;
    private final DiagnosisService diagnosis;
    private final TechnicianService technicians;
    private final PartService parts;
    private final RepairLifecycleService lifecycle;
    private final FileStorageService files;
    private final ApplicationEventPublisher events;
    private final AppProperties props;

    public RepairService(RepairRequestRepository repairs, RepairEstimateRepository estimates,
                         RepairTrackingRepository tracking, ReviewRepository reviews, UserRepository users,
                         TechnicianRepository technicianRepo, DeviceService devices, DiagnosisService diagnosis,
                         TechnicianService technicians, PartService parts, RepairLifecycleService lifecycle,
                         FileStorageService files, ApplicationEventPublisher events, AppProperties props) {
        this.repairs = repairs;
        this.estimates = estimates;
        this.tracking = tracking;
        this.reviews = reviews;
        this.users = users;
        this.technicianRepo = technicianRepo;
        this.devices = devices;
        this.diagnosis = diagnosis;
        this.technicians = technicians;
        this.parts = parts;
        this.lifecycle = lifecycle;
        this.files = files;
        this.events = events;
        this.props = props;
    }

    // ---------- customer ----------

    /**
     * Creates the request, runs the rule-based diagnosis automatically, moves it
     * to DIAGNOSED and notifies the best-matching technicians.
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
        repairs.save(r);
        lifecycle.recordCreated(r, customer);

        List<Finding> findings = diagnosis.diagnose(r);
        Finding top = findings.get(0);
        r.setPrimaryCategory(top.category());
        r.setDiagnosisConfidence(top.confidence());
        lifecycle.transition(r, RepairStatus.DIAGNOSED, null,
                "Automatic rule-based diagnosis: " + top.category().getLabel() + " (" + top.confidence() + "% confidence)");
        events.publishEvent(new RepairEvents.RepairSubmitted(r.getId()));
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

    public RepairDetailDto cancel(AuthPrincipal me, Long id, String note) {
        RepairRequest r = find(id);
        if (!me.isAdmin()) {
            requireOwner(me, r);
        }
        lifecycle.transition(r, RepairStatus.CANCELLED, users.getReferenceById(me.userId()),
                note == null || note.isBlank() ? "Cancelled" : note);
        estimates.findByRepairRequestIdOrderByTotalCostAsc(id).stream()
                .filter(e -> e.getStatus() == EstimateStatus.PENDING)
                .forEach(e -> e.setStatus(EstimateStatus.REJECTED));
        return detail(me, id);
    }

    public RepairDetailDto acceptEstimate(AuthPrincipal me, Long id, Long estimateId) {
        RepairRequest r = find(id);
        requireOwner(me, r);
        RepairEstimate chosen = estimates.findById(estimateId)
                .filter(e -> e.getRepairRequest().getId().equals(id))
                .orElseThrow(() -> ApiException.notFound("Estimate", estimateId));
        if (chosen.getStatus() != EstimateStatus.PENDING) {
            throw ApiException.conflict("Only pending estimates can be accepted");
        }
        if (chosen.getValidUntil().isBefore(LocalDateTime.now())) {
            throw ApiException.conflict("This estimate has expired");
        }
        chosen.setStatus(EstimateStatus.ACCEPTED);
        estimates.findByRepairRequestIdOrderByTotalCostAsc(id).stream()
                .filter(e -> e != chosen && e.getStatus() == EstimateStatus.PENDING)
                .forEach(e -> e.setStatus(EstimateStatus.REJECTED));
        r.setAcceptedEstimate(chosen);
        r.setAssignedTechnician(chosen.getTechnician());
        lifecycle.transition(r, RepairStatus.ESTIMATE_APPROVED, users.getReferenceById(me.userId()),
                "Accepted quotation of ₹" + chosen.getTotalCost().toPlainString() + " from "
                        + chosen.getTechnician().getBusinessName());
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

    @Transactional(readOnly = true)
    public List<RecommendationDto> recommendations(AuthPrincipal me, Long id, int limit) {
        RepairRequest r = find(id);
        requireCanView(me, r);
        return technicians.recommend(r, limit);
    }

    // ---------- technician ----------

    public EstimateDto submitEstimate(AuthPrincipal me, Long id, EstimateCreate in) {
        RepairRequest r = find(id);
        Technician tech = technicians.byUser(me.userId());
        if (!r.getStatus().isOpenForEstimates()) {
            throw ApiException.conflict("This repair is not accepting quotations");
        }
        if (estimates.existsByRepairRequestIdAndTechnicianId(id, tech.getId())) {
            throw ApiException.conflict("You have already quoted for this repair");
        }
        Part part = null;
        BigDecimal partsCost = in.partsCost() == null ? BigDecimal.ZERO : in.partsCost();
        if (in.partId() != null) {
            part = parts.find(in.partId());
            if (part.getDeviceCategory() != r.getDevice().getDeviceModel().getCategory()) {
                throw ApiException.badRequest("The selected part is not for this type of device");
            }
            if (in.partsCost() == null) {
                partsCost = part.getPrice();
            }
        }
        RepairEstimate e = new RepairEstimate();
        e.setRepairRequest(r);
        e.setTechnician(tech);
        e.setPart(part);
        e.setLabourCost(in.labourCost());
        e.setPartsCost(partsCost);
        e.setTotalCost(in.labourCost().add(partsCost));
        e.setEstimatedDays(in.estimatedDays());
        e.setWarrantyDays(in.warrantyDays());
        e.setNotes(in.notes());
        e.setValidUntil(LocalDateTime.now().plusDays(props.estimates().validityDays()));
        estimates.save(e);
        if (r.getStatus() == RepairStatus.DIAGNOSED) {
            lifecycle.transition(r, RepairStatus.ESTIMATE_PROVIDED, null, "First quotation received");
        }
        events.publishEvent(new RepairEvents.EstimateSubmitted(e.getId()));
        return DtoMapper.estimate(e);
    }

    public EstimateDto withdrawEstimate(AuthPrincipal me, Long estimateId) {
        Technician tech = technicians.byUser(me.userId());
        RepairEstimate e = estimates.findById(estimateId)
                .filter(x -> x.getTechnician().getId().equals(tech.getId()))
                .orElseThrow(() -> ApiException.notFound("Estimate", estimateId));
        if (e.getStatus() != EstimateStatus.PENDING) {
            throw ApiException.conflict("Only pending estimates can be withdrawn");
        }
        e.setStatus(EstimateStatus.WITHDRAWN);
        reopenIfNoActiveQuotes(e.getRepairRequest(), "All quotations were withdrawn; reopened for quotes");
        return DtoMapper.estimate(e);
    }

    /** Moves ESTIMATE_PROVIDED back to DIAGNOSED when no pending quotation is left. */
    public void reopenIfNoActiveQuotes(RepairRequest r, String note) {
        if (r.getStatus() == RepairStatus.ESTIMATE_PROVIDED
                && estimates.countByRepairRequestIdAndStatus(r.getId(), EstimateStatus.PENDING) == 0) {
            lifecycle.transition(r, RepairStatus.DIAGNOSED, null, note);
        }
    }

    public RepairDetailDto start(AuthPrincipal me, Long id, String note) {
        RepairRequest r = assignedTo(me, id);
        lifecycle.transition(r, RepairStatus.IN_PROGRESS, users.getReferenceById(me.userId()),
                note == null || note.isBlank() ? "Repair work started" : note);
        return detail(me, id);
    }

    public RepairDetailDto complete(AuthPrincipal me, Long id, String note) {
        RepairRequest r = assignedTo(me, id);
        lifecycle.transition(r, RepairStatus.COMPLETED, users.getReferenceById(me.userId()),
                note == null || note.isBlank() ? "Repair completed" : note);
        r.setCompletedAt(LocalDateTime.now());
        Technician t = r.getAssignedTechnician();
        t.setCompletedJobs(t.getCompletedJobs() + 1);
        RepairEstimate accepted = r.getAcceptedEstimate();
        if (accepted != null && accepted.getPart() != null) {
            parts.confirmFitmentFromRepair(r.getDevice().getDeviceModel(), accepted.getPart());
        }
        return detail(me, id);
    }

    @Transactional(readOnly = true)
    public List<RepairSummaryDto> assigned(Long userId) {
        Technician t = technicians.byUser(userId);
        return repairs.findByAssignedTechnicianIdOrderByUpdatedAtDesc(t.getId()).stream().map(this::summary).toList();
    }

    @Transactional(readOnly = true)
    public List<EstimateDto> myEstimates(Long userId) {
        Technician t = technicians.byUser(userId);
        return estimates.findByTechnicianIdOrderByCreatedAtDesc(t.getId()).stream()
                .map(e -> DtoMapper.estimate(e)).toList();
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
        List<RepairEstimate> ests = estimates.findByRepairRequestIdOrderByTotalCostAsc(id);
        ReviewDto review = reviews.findByRepairRequestId(id).map(DtoMapper::review).orElse(null);
        return new RepairDetailDto(DtoMapper.summary(r, ests.size()), r.getDescription(), Set.copyOf(r.getSymptoms()),
                List.copyOf(r.getImages()), DtoMapper.device(r.getDevice()), r.getLatitude(), r.getLongitude(),
                r.getDiagnosisConfidence(), DtoMapper.findings(diagnosis.diagnose(r)),
                tracking.findByRepairRequestIdOrderByCreatedAtAscIdAsc(id).stream().map(DtoMapper::tracking).toList(),
                ests.stream().map(DtoMapper::estimate).toList(), review, allowedActions(me, r, ests, review != null));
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
            if (t != null && (r.getStatus().isOpenForEstimates()
                    || (r.getAssignedTechnician() != null && r.getAssignedTechnician().getId().equals(t.getId()))
                    || estimates.existsByRepairRequestIdAndTechnicianId(r.getId(), t.getId()))) {
                return;
            }
        }
        throw ApiException.forbidden("You cannot view this repair request");
    }

    private RepairSummaryDto summary(RepairRequest r) {
        return DtoMapper.summary(r, estimates.findByRepairRequestIdOrderByTotalCostAsc(r.getId()).size());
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

    private List<String> allowedActions(AuthPrincipal me, RepairRequest r, List<RepairEstimate> ests,
                                        boolean reviewed) {
        List<String> a = new ArrayList<>();
        RepairStatus s = r.getStatus();
        boolean owner = r.getCustomer().getId().equals(me.userId());
        if ((owner || me.isAdmin()) && s.canTransitionTo(RepairStatus.CANCELLED)) {
            a.add("CANCEL");
        }
        if (owner) {
            if (s == RepairStatus.ESTIMATE_PROVIDED) {
                a.add("ACCEPT_ESTIMATE");
            }
            if (s == RepairStatus.COMPLETED && !reviewed) {
                a.add("REVIEW");
            }
            if (!s.isTerminal() && r.getImages().size() < MAX_IMAGES) {
                a.add("UPLOAD_IMAGES");
            }
        }
        if (me.is(Role.TECHNICIAN)) {
            Technician t = technicianRepo.findByUserId(me.userId()).orElse(null);
            if (t != null) {
                boolean quoted = ests.stream().anyMatch(e -> e.getTechnician().getId().equals(t.getId()));
                boolean assigned = r.getAssignedTechnician() != null && r.getAssignedTechnician().getId().equals(t.getId());
                if (s.isOpenForEstimates() && !quoted) {
                    a.add("QUOTE");
                }
                if (ests.stream().anyMatch(e -> e.getTechnician().getId().equals(t.getId())
                        && e.getStatus() == EstimateStatus.PENDING)) {
                    a.add("WITHDRAW_QUOTE");
                }
                if (assigned && s == RepairStatus.ESTIMATE_APPROVED) {
                    a.add("START");
                }
                if (assigned && s == RepairStatus.IN_PROGRESS) {
                    a.add("COMPLETE");
                }
            }
        }
        return a;
    }
}
