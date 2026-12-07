package com.repairloop.service.engine;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.repairloop.domain.DeviceCategory;
import com.repairloop.domain.RepairCategory;

/**
 * Weighted multi-criteria ranking of technicians.
 *
 * <pre>
 * score = 100 * sum(w_i * s_i) / sum(w_i)   over the components that are available
 *
 * rating       Bayesian average  (C*m + n*avg) / (C + n), divided by 5
 * expertise    0.6*skill coverage + 0.2*device category supported + 0.2*min(years,10)/10
 * cost         cheapest candidate cost / this candidate's cost (quote if any, else labour rate)
 * availability 0 when unavailable, otherwise 1 - activeJobs/maxActiveJobs
 * distance     exp(-km / decayKm); dropped (weights renormalised) when location unknown
 * </pre>
 */
public final class TechnicianScorer {

    static final double PRIOR_MEAN = 3.5;
    static final double PRIOR_WEIGHT = 5;

    public record Weights(double rating, double expertise, double cost, double availability, double distance,
                          double distanceDecayKm) {
    }

    public record Candidate(Long technicianId, double avgRating, int ratingCount, Set<RepairCategory> skills,
                            Set<DeviceCategory> deviceCategories, int yearsExperience, BigDecimal cost,
                            boolean available, int activeJobs, int maxActiveJobs, Double latitude, Double longitude) {
    }

    public record Need(DeviceCategory deviceCategory, Set<RepairCategory> categories, Double latitude,
                       Double longitude) {
    }

    public record Ranked(Long technicianId, double score, Map<String, Double> breakdown, Double distanceKm) {
    }

    private final Weights weights;

    public TechnicianScorer(Weights weights) {
        this.weights = weights;
    }

    public List<Ranked> rank(Need need, List<Candidate> candidates) {
        BigDecimal minCost = candidates.stream().map(Candidate::cost)
                .filter(c -> c != null && c.signum() > 0).min(Comparator.naturalOrder()).orElse(null);
        List<Ranked> out = new ArrayList<>();
        for (Candidate c : candidates) {
            out.add(score(need, c, minCost));
        }
        out.sort(Comparator.comparingDouble(Ranked::score).reversed());
        return out;
    }

    Ranked score(Need need, Candidate c, BigDecimal minCost) {
        Map<String, Double> parts = new LinkedHashMap<>();
        double weighted = 0;
        double weightSum = 0;

        double rating = ratingScore(c.avgRating(), c.ratingCount());
        parts.put("rating", round(rating));
        weighted += weights.rating() * rating;
        weightSum += weights.rating();

        double expertise = expertiseScore(need, c);
        parts.put("expertise", round(expertise));
        weighted += weights.expertise() * expertise;
        weightSum += weights.expertise();

        double cost = (minCost == null || c.cost() == null || c.cost().signum() <= 0)
                ? 0.5 : minCost.doubleValue() / c.cost().doubleValue();
        parts.put("cost", round(cost));
        weighted += weights.cost() * cost;
        weightSum += weights.cost();

        double availability = availabilityScore(c);
        parts.put("availability", round(availability));
        weighted += weights.availability() * availability;
        weightSum += weights.availability();

        Double km = null;
        if (need.latitude() != null && need.longitude() != null && c.latitude() != null && c.longitude() != null) {
            km = haversineKm(need.latitude(), need.longitude(), c.latitude(), c.longitude());
            double distance = Math.exp(-km / weights.distanceDecayKm());
            parts.put("distance", round(distance));
            weighted += weights.distance() * distance;
            weightSum += weights.distance();
        }

        double total = weightSum == 0 ? 0 : 100 * weighted / weightSum;
        return new Ranked(c.technicianId(), round(total), parts, km == null ? null : round(km));
    }

    static double ratingScore(double avg, int count) {
        double bayes = (PRIOR_WEIGHT * PRIOR_MEAN + count * avg) / (PRIOR_WEIGHT + count);
        return bayes / 5.0;
    }

    static double expertiseScore(Need need, Candidate c) {
        Set<RepairCategory> required = need.categories();
        double coverage;
        if (required == null || required.isEmpty()) {
            coverage = 0.5;
        } else {
            long hits = required.stream().filter(c.skills()::contains).count();
            coverage = (double) hits / required.size();
        }
        double device = need.deviceCategory() != null && c.deviceCategories().contains(need.deviceCategory()) ? 1 : 0;
        double experience = Math.min(c.yearsExperience(), 10) / 10.0;
        return 0.6 * coverage + 0.2 * device + 0.2 * experience;
    }

    static double availabilityScore(Candidate c) {
        if (!c.available() || c.maxActiveJobs() <= 0) {
            return 0;
        }
        return Math.max(0, 1 - (double) c.activeJobs() / c.maxActiveJobs());
    }

    public static double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        double r = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * r * Math.asin(Math.sqrt(a));
    }

    static double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
