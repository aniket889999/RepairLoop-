package com.repairloop.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.repairloop.common.ApiException;
import com.repairloop.domain.RepairRequest;
import com.repairloop.domain.RepairStatus;
import com.repairloop.domain.RepairTracking;
import com.repairloop.domain.User;
import com.repairloop.repository.RepairTrackingRepository;

/**
 * Repair tracking: the single place where a repair's status changes. Enforces the
 * state machine, writes the tracking entry and publishes an event.
 */
@Service
public class RepairLifecycleService {

    private static final Logger log = LoggerFactory.getLogger(RepairLifecycleService.class);

    private final RepairTrackingRepository tracking;
    private final ApplicationEventPublisher events;

    public RepairLifecycleService(RepairTrackingRepository tracking, ApplicationEventPublisher events) {
        this.tracking = tracking;
        this.events = events;
    }

    /** Records the initial SUBMITTED entry for a newly created request. */
    @Transactional
    public void recordCreated(RepairRequest r, User by, String note) {
        save(r, null, RepairStatus.SUBMITTED, note, by);
        events.publishEvent(new RepairEvents.StatusChanged(r.getId(), null, RepairStatus.SUBMITTED, note));
    }

    /**
     * @param by the acting user, or null for automatic system transitions
     */
    @Transactional
    public void transition(RepairRequest r, RepairStatus to, User by, String note) {
        RepairStatus from = r.getStatus();
        if (!from.canTransitionTo(to)) {
            throw ApiException.conflict("Cannot move a repair from " + from.getLabel() + " to " + to.getLabel());
        }
        r.setStatus(to);
        save(r, from, to, note, by);
        log.info("Repair {} {} -> {} by {}", r.getId(), from, to, by == null ? "system" : by.getEmail());
        events.publishEvent(new RepairEvents.StatusChanged(r.getId(), from, to, note));
    }

    private void save(RepairRequest r, RepairStatus from, RepairStatus to, String note, User by) {
        RepairTracking t = new RepairTracking();
        t.setRepairRequest(r);
        t.setFromStatus(from);
        t.setToStatus(to);
        t.setNote(note != null && note.length() > 500 ? note.substring(0, 497) + "..." : note);
        t.setChangedBy(by);
        tracking.save(t);
    }
}
