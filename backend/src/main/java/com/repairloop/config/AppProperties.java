package com.repairloop.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Strongly typed application settings bound from the {@code app.*} namespace.
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        String publicUrl,
        Jwt jwt,
        Security security,
        Mail mail,
        Cors cors,
        Upload upload,
        Ranking ranking,
        Estimates estimates,
        Seed seed) {

    public record Jwt(String secret, long expirationMinutes) {
    }

    /**
     * Brute-force protection.
     *
     * @param maxFailedLogins     consecutive wrong passwords before an account is locked
     * @param lockMinutes         how long a locked account stays locked
     * @param loginAttemptsPerIp  login attempts allowed per client IP per window
     * @param rateWindowMinutes   length of the rate-limit window
     * @param resetRequestsPerIp  password-reset requests allowed per client IP per window
     * @param resetTokenMinutes   lifetime of a password-reset link
     */
    public record Security(int maxFailedLogins, long lockMinutes, int loginAttemptsPerIp, long rateWindowMinutes,
                           int resetRequestsPerIp, long resetTokenMinutes) {
    }

    /**
     * @param from          sender address
     * @param notifications also send in-app notifications by email
     * @param logContent    development only: log email bodies when no SMTP server is configured
     */
    public record Mail(String from, boolean notifications, boolean logContent) {
    }

    public record Cors(List<String> allowedOrigins) {
    }

    /** @param storage {@code local} (disk) or {@code s3} (any S3-compatible object store) */
    public record Upload(String storage, String dir, long maxBytes, List<String> allowedTypes, S3 s3) {
    }

    public record S3(String bucket, String region, String endpoint, String prefix) {
    }

    /**
     * Weights of the technician ranking algorithm. They need not sum to 1;
     * the scorer normalises over the components that are available.
     */
    public record Ranking(double ratingWeight, double expertiseWeight, double costWeight,
                          double availabilityWeight, double distanceWeight,
                          double distanceDecayKm, int notifyTopTechnicians) {
    }

    public record Estimates(int validityDays) {
    }

    /**
     * @param demoData      load demo users, technicians and repairs on an empty database
     * @param adminEmail    bootstrap administrator created when no admin exists
     * @param adminPassword password of the bootstrap administrator; generated when empty
     */
    public record Seed(boolean demoData, String adminEmail, String adminPassword) {
    }
}
