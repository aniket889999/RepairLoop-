package com.repairloop.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Strongly typed application settings bound from the {@code app.*} namespace.
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        Jwt jwt,
        Cors cors,
        Upload upload,
        Ranking ranking,
        Estimates estimates,
        Seed seed) {

    public record Jwt(String secret, long expirationMinutes) {
    }

    public record Cors(List<String> allowedOrigins) {
    }

    public record Upload(String dir, long maxBytes, List<String> allowedTypes) {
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
     * @param adminPassword password of the bootstrap administrator
     */
    public record Seed(boolean demoData, String adminEmail, String adminPassword) {
    }
}
