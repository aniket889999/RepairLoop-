package com.repairloop.jobs;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.repairloop.config.AppProperties;
import com.repairloop.domain.EstimateStatus;
import com.repairloop.domain.RepairEstimate;
import com.repairloop.domain.RepairRequest;
import com.repairloop.domain.RepairStatus;
import com.repairloop.repository.PasswordResetTokenRepository;
import com.repairloop.repository.RepairEstimateRepository;
import com.repairloop.repository.RepairRequestRepository;
import com.repairloop.service.NotificationService;
import com.repairloop.service.RepairService;

/**
 * Background automation: keeps the marketplace moving without manual intervention.
 * Each job takes a database lease first, so only one API instance runs it per tick.
 */
@Component
public class ScheduledJobs {

    private static final Logger log = LoggerFactory.getLogger(ScheduledJobs.class);

    private final RepairEstimateRepository estimates;
    private final RepairRequestRepository repairs;
    private final RepairService repairService;
    private final NotificationService notifications;
    private final AppProperties props;
    private final PasswordResetTokenRepository resetTokens;
    private final JobLock locks;
    private final TransactionTemplate tx;

    public ScheduledJobs(RepairEstimateRepository estimates, RepairRequestRepository repairs,
                         RepairService repairService, NotificationService notifications, AppProperties props,
                         PasswordResetTokenRepository resetTokens, JobLock locks, PlatformTransactionManager txm) {
        this.resetTokens = resetTokens;
        this.locks = locks;
        this.tx = new TransactionTemplate(txm);
        this.estimates = estimates;
        this.repairs = repairs;
        this.repairService = repairService;
        this.notifications = notifications;
        this.props = props;
    }

    @Scheduled(cron = "${app.jobs.estimate-expiry-cron}")
    void scheduledExpireEstimates() {
        locks.runExclusively("expire-estimates", Duration.ofMinutes(10), () -> tx.execute(s -> expireEstimates()));
    }

    @Scheduled(cron = "${app.jobs.stale-request-cron}")
    void scheduledRemindStaleRequests() {
        locks.runExclusively("remind-stale-requests", Duration.ofMinutes(10),
                () -> tx.execute(s -> remindStaleRequests()));
    }

    @Scheduled(cron = "${app.jobs.cleanup-cron:0 30 3 * * *}")
    void scheduledCleanup() {
        locks.runExclusively("cleanup", Duration.ofMinutes(10),
                () -> tx.execute(s -> resetTokens.deleteExpiredBefore(LocalDateTime.now().minusDays(1))));
    }

    /** Expires stale quotations and reopens requests that have no live quotation left. */
    @Transactional
    public int expireEstimates() {
        List<RepairEstimate> stale = estimates.findByStatusAndValidUntilBefore(EstimateStatus.PENDING,
                LocalDateTime.now());
        for (RepairEstimate e : stale) {
            e.setStatus(EstimateStatus.EXPIRED);
            notifications.notify(e.getTechnician().getUser(), "Quotation expired",
                    "Your quotation for \"" + e.getRepairRequest().getTitle() + "\" expired.",
                    "/technician/jobs");
        }
        stale.stream().map(RepairEstimate::getRepairRequest).distinct()
                .forEach(r -> repairService.reopenIfNoActiveQuotes(r, "All quotations expired; reopened for quotes"));
        if (!stale.isEmpty()) {
            log.info("Expired {} quotation(s)", stale.size());
        }
        return stale.size();
    }

    /** Re-broadcasts diagnosed requests that received no quotation within 24 hours to a wider set of technicians. */
    @Transactional
    public int remindStaleRequests() {
        List<RepairRequest> stale = repairs.findByStatusAndCreatedAtBefore(RepairStatus.DIAGNOSED,
                LocalDateTime.now().minusHours(24));
        int widened = props.ranking().notifyTopTechnicians() * 2;
        for (RepairRequest r : stale) {
            notifications.notifyTopTechnicians(r, widened, "Repair job still waiting for a quotation");
        }
        if (!stale.isEmpty()) {
            log.info("Re-broadcast {} stale repair request(s)", stale.size());
        }
        return stale.size();
    }
}
