package com.repairloop.jobs;

import java.lang.management.ManagementFactory;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Database lease that lets exactly one API instance run a scheduled job, so running several
 * replicas does not send duplicate notifications. A lease expires on its own if its holder
 * dies, and it is kept for a minimum time so another node whose clock is slightly behind
 * does not run the same tick again.
 */
@Component
public class JobLock {

    private static final Logger log = LoggerFactory.getLogger(JobLock.class);
    private static final Duration MIN_HOLD = Duration.ofSeconds(30);

    private final JdbcTemplate jdbc;
    private final String nodeId = ManagementFactory.getRuntimeMXBean().getName();

    public JobLock(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Runs {@code task} if this node gets the lease; returns null if another node holds it. */
    public <T> T runExclusively(String name, Duration maxHold, Supplier<T> task) {
        LocalDateTime start = LocalDateTime.now();
        if (!acquire(name, start, start.plus(maxHold))) {
            log.debug("Job '{}' skipped: lease held by another instance", name);
            return null;
        }
        try {
            return task.get();
        } finally {
            LocalDateTime releaseAt = later(LocalDateTime.now(), start.plus(MIN_HOLD));
            jdbc.update("UPDATE job_locks SET locked_until = ? WHERE name = ? AND locked_by = ?",
                    Timestamp.valueOf(releaseAt), name, nodeId);
        }
    }

    boolean acquire(String name, LocalDateTime now, LocalDateTime until) {
        int updated = jdbc.update(
                "UPDATE job_locks SET locked_until = ?, locked_at = ?, locked_by = ? WHERE name = ? AND locked_until <= ?",
                Timestamp.valueOf(until), Timestamp.valueOf(now), nodeId, name, Timestamp.valueOf(now));
        if (updated == 1) {
            return true;
        }
        try {
            return jdbc.update("INSERT INTO job_locks (name, locked_until, locked_at, locked_by) VALUES (?, ?, ?, ?)",
                    name, Timestamp.valueOf(until), Timestamp.valueOf(now), nodeId) == 1;
        } catch (DuplicateKeyException held) {
            return false;
        }
    }

    private static LocalDateTime later(LocalDateTime a, LocalDateTime b) {
        return a.isAfter(b) ? a : b;
    }
}
