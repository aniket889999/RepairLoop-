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
import com.repairloop.repository.UserRepository;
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
    private final UserRepository users;
    private final AppProperties props;
    private final EmailService email;

    public NotificationService(NotificationRepository notifications, RepairRequestRepository repairs,
                               RepairEstimateRepository estimates, TechnicianRepository technicianRepo,
                               UserRepository users, AppProperties props, EmailService email) {
        this.users = users;
        this.email = email;
        this.notifications = notifications;
        this.repairs = repairs;
        this.estimates = estimates;
        this.technicianRepo = technicianRepo;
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
        if (e.from() == null) {
            notify(r.getCustomer(), "Repair request submitted",
                    "\"" + r.getTitle() + "\" was diagnosed and estimated. Choose a technician to continue.", link);
            return;
        }
        String msg = "\"" + r.getTitle() + "\" is now: " + e.to().getLabel()
                + (e.note() == null ? "" : " — " + e.note());
        notify(r.getCustomer(), "Repair status updated", msg, link);
        if (e.to() == RepairStatus.IN_PROGRESS && r.getAssignedTechnician() != null) {
            notify(r.getAssignedTechnician().getUser(), "Quotation approved",
                    "The customer approved your quotation for \"" + r.getTitle() + "\". You can start the repair.",
                    link);
        }
    }

    @EventListener
    public void onTechnicianAssigned(RepairEvents.TechnicianAssigned e) {
        RepairRequest r = repairs.findById(e.repairId()).orElseThrow();
        technicianRepo.findById(e.technicianId()).ifPresent(t -> notify(t.getUser(), "New repair job assigned",
                r.getDevice().getDeviceModel().displayName() + ": " + r.getTitle()
                        + ". Inspect the device, then send your quotation.", "/repairs/" + r.getId()));
    }

    @EventListener
    public void onQuotationSubmitted(RepairEvents.QuotationSubmitted e) {
        RepairEstimate q = estimates.findById(e.estimateId()).orElseThrow();
        RepairRequest r = q.getRepairRequest();
        notify(r.getCustomer(), "Quotation received",
                q.getTechnician().getBusinessName() + " quoted ₹" + q.getTotalCost().toPlainString() + " for \""
                        + r.getTitle() + "\". Compare it with the estimate and approve or reject it.",
                "/repairs/" + r.getId());
    }

    @EventListener
    public void onNotice(RepairEvents.Notice e) {
        users.findById(e.userId()).ifPresent(u -> notify(u, e.title(), e.message(), e.link()));
    }

    /** Reminds the customer that a request is still waiting for a technician. */
    public void remindToAssign(RepairRequest r, List<RecommendationDto> top) {
        String names = top.stream().limit(3).map(x -> x.technician().businessName()).toList().toString()
                .replaceAll("[\\[\\]]", "");
        notify(r.getCustomer(), "Choose a technician",
                "\"" + r.getTitle() + "\" is still waiting for a technician."
                        + (names.isBlank() ? "" : " Top matches: " + names + "."), "/repairs/" + r.getId());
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
