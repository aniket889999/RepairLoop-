package com.repairloop.jobs;

import java.time.Duration;
import java.time.LocalDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.repairloop.domain.RepairRequest;
import com.repairloop.domain.RepairStatus;
import com.repairloop.repository.PasswordResetTokenRepository;
import com.repairloop.repository.RepairRequestRepository;
import com.repairloop.service.NotificationService;
import com.repairloop.service.TechnicianService;

/**
 * Background automation: reminders so no repair gets stuck, and housekeeping.
 * Each job takes a database lease first, so only one API instance runs it per tick.
 */
@Component
public class ScheduledJobs {

    private static final Logger log = LoggerFactory.getLogger(ScheduledJobs.class);

    private final RepairRequestRepository repairs;
    private final TechnicianService technicians;
    private final NotificationService notifications;
    private final PasswordResetTokenRepository resetTokens;
    private final JobLock locks;
    private final TransactionTemplate tx;

    public ScheduledJobs(RepairRequestRepository repairs, TechnicianService technicians,
                         NotificationService notifications, PasswordResetTokenRepository resetTokens, JobLock locks,
                         PlatformTransactionManager txm) {
        this.repairs = repairs;
        this.technicians = technicians;
        this.notifications = notifications;
        this.resetTokens = resetTokens;
        this.locks = locks;
        this.tx = new TransactionTemplate(txm);
    }

    @Scheduled(cron = "${app.jobs.stale-request-cron}")
    void scheduledReminders() {
        locks.runExclusively("send-reminders", Duration.ofMinutes(10), () -> tx.execute(s -> sendReminders()));
    }

    @Scheduled(cron = "${app.jobs.cleanup-cron:0 30 3 * * *}")
    void scheduledCleanup() {
        locks.runExclusively("cleanup", Duration.ofMinutes(10),
                () -> tx.execute(s -> resetTokens.deleteExpiredBefore(LocalDateTime.now().minusDays(1))));
    }

    /**
     * Daily reminders: requests waiting more than a day for a technician (customer), assigned jobs
     * not yet inspected (technician), and quotations waiting three days for a decision (customer).
     * Returns the number of reminders sent.
     */
    @Transactional
    public int sendReminders() {
        LocalDateTime now = LocalDateTime.now();
        int sent = 0;
        for (RepairRequest r : repairs.findByStatusAndUpdatedAtBefore(RepairStatus.SUBMITTED, now.minusHours(24))) {
            notifications.remindToAssign(r, technicians.recommend(r, 3));
            sent++;
        }
        for (RepairRequest r : repairs.findByStatusAndUpdatedAtBefore(RepairStatus.TECHNICIAN_ASSIGNED,
                now.minusHours(24))) {
            notifications.notify(r.getAssignedTechnician().getUser(), "Inspection pending",
                    "\"" + r.getTitle() + "\" was assigned to you over a day ago. Start the inspection or decline it.",
                    "/repairs/" + r.getId());
            sent++;
        }
        for (RepairRequest r : repairs.findByStatusAndUpdatedAtBefore(RepairStatus.QUOTATION_PROVIDED,
                now.minusDays(3))) {
            notifications.notify(r.getCustomer(), "Quotation waiting for you",
                    "The quotation for \"" + r.getTitle() + "\" is waiting for your approval.",
                    "/repairs/" + r.getId());
            sent++;
        }
        if (sent > 0) {
            log.info("Sent {} reminder(s)", sent);
        }
        return sent;
    }
}
