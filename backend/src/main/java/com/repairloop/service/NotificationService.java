package com.repairloop.service;

import java.util.List;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.repairloop.common.ApiException;
import com.repairloop.config.AppProperties;
import com.repairloop.domain.Notification;
import com.repairloop.domain.RepairEstimate;
import com.repairloop.domain.RepairRequest;
import com.repairloop.domain.RepairStatus;
import com.repairloop.domain.User;
import com.repairloop.repository.NotificationRepository;
import com.repairloop.repository.RepairEstimateRepository;
import com.repairloop.repository.RepairRequestRepository;
import com.repairloop.repository.TechnicianRepository;
import com.repairloop.web.dto.AdminDtos.NotificationDto;
import com.repairloop.web.dto.TechnicianDtos.RecommendationDto;

/** In-app notifications (also emailed when SMTP is configured), created automatically from domain events. */
@Service
@Transactional
public class NotificationService {

    private final NotificationRepository notifications;
    private final RepairRequestRepository repairs;
    private final RepairEstimateRepository estimates;
    private final TechnicianRepository technicianRepo;
    private final TechnicianService technicians;
    private final AppProperties props;
    private final EmailService email;

    public NotificationService(NotificationRepository notifications, RepairRequestRepository repairs,
                               RepairEstimateRepository estimates, TechnicianRepository technicianRepo,
                               TechnicianService technicians, AppProperties props, EmailService email) {
        this.email = email;
        this.notifications = notifications;
        this.repairs = repairs;
        this.estimates = estimates;
        this.technicianRepo = technicianRepo;
        this.technicians = technicians;
        this.props = props;
    }

    public void notify(User to, String title, String message, String link) {
        Notification n = new Notification();
        n.setRecipient(to);
        n.setTitle(title);
        n.setMessage(message);
        n.setLink(link);
        notifications.save(n);
        if (email.notificationsEnabled() && to.isEnabled()) {
            String url = link == null ? props.publicUrl() : props.publicUrl().replaceAll("/+$", "") + link;
            email.send(to.getEmail(), "RepairLoop: " + title, message + "\n\nView it in RepairLoop: " + url);
        }
    }

    @EventListener
    public void onStatusChanged(RepairEvents.StatusChanged e) {
        RepairRequest r = repairs.findById(e.repairId()).orElseThrow();
        String link = "/repairs/" + r.getId();
        String msg = "\"" + r.getTitle() + "\" is now: " + e.to().getLabel()
                + (e.note() == null ? "" : " — " + e.note());
        notify(r.getCustomer(), "Repair status updated", msg, link);
        if (r.getAssignedTechnician() != null
                && (e.to() == RepairStatus.ESTIMATE_APPROVED || e.to() == RepairStatus.CANCELLED)) {
            notify(r.getAssignedTechnician().getUser(),
                    e.to() == RepairStatus.ESTIMATE_APPROVED ? "Your quotation was accepted" : "Repair cancelled",
                    msg, link);
        }
    }

    /** Pushes a new job to the best-matching technicians as soon as it is diagnosed. */
    @EventListener
    public void onRepairSubmitted(RepairEvents.RepairSubmitted e) {
        RepairRequest r = repairs.findById(e.repairId()).orElseThrow();
        notifyTopTechnicians(r, props.ranking().notifyTopTechnicians(), "New repair job matches your skills");
    }

    public int notifyTopTechnicians(RepairRequest r, int limit, String title) {
        List<RecommendationDto> top = technicians.recommend(r, limit);
        for (RecommendationDto rec : top) {
            technicianRepo.findById(rec.technician().id()).ifPresent(t -> notify(t.getUser(), title,
                    r.getDevice().getDeviceModel().displayName() + ": " + r.getTitle() + " (match score "
                            + Math.round(rec.score()) + ")", "/technician/jobs"));
        }
        return top.size();
    }

    @EventListener
    public void onEstimateSubmitted(RepairEvents.EstimateSubmitted e) {
        RepairEstimate est = estimates.findById(e.estimateId()).orElseThrow();
        RepairRequest r = est.getRepairRequest();
        notify(r.getCustomer(), "New quotation received",
                est.getTechnician().getBusinessName() + " quoted ₹" + est.getTotalCost().toPlainString()
                        + " for \"" + r.getTitle() + "\"", "/repairs/" + r.getId());
    }

    @Transactional(readOnly = true)
    public List<NotificationDto> mine(Long userId) {
        return notifications.findTop50ByRecipientIdOrderByCreatedAtDesc(userId).stream()
                .map(DtoMapper::notification).toList();
    }

    @Transactional(readOnly = true)
    public long unread(Long userId) {
        return notifications.countByRecipientIdAndReadFalse(userId);
    }

    public void markRead(Long userId, Long id) {
        Notification n = notifications.findById(id).filter(x -> x.getRecipient().getId().equals(userId))
                .orElseThrow(() -> ApiException.notFound("Notification", id));
        n.setRead(true);
    }

    public int markAllRead(Long userId) {
        return notifications.markAllRead(userId);
    }
}
