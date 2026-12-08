package com.repairloop.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.repairloop.domain.DeviceCategory;
import com.repairloop.domain.RepairCategory;
import com.repairloop.service.engine.TechnicianScorer;
import com.repairloop.service.engine.TechnicianScorer.Candidate;
import com.repairloop.service.engine.TechnicianScorer.Need;
import com.repairloop.service.engine.TechnicianScorer.Ranked;

class TechnicianScorerTest {

    private final TechnicianScorer scorer = new TechnicianScorer(
            new TechnicianScorer.Weights(0.25, 0.25, 0.20, 0.15, 0.10, 0.05, 15));

    private static Candidate tech(long id, double rating, int count, Set<RepairCategory> skills, int cost,
                                  boolean available, int active, Double lat, Double lng) {
        return new Candidate(id, rating, count, skills, Set.of(DeviceCategory.LAPTOP), 5, 10, BigDecimal.valueOf(cost),
                available, active, 5, lat, lng);
    }

    private final Need need = new Need(DeviceCategory.LAPTOP, Set.of(RepairCategory.KEYBOARD), 12.9166, 77.6101);

    @Test
    void betterOnEveryCriterionRanksFirst() {
        List<Ranked> r = scorer.rank(need, List.of(
                tech(1, 3.0, 10, Set.of(), 2000, true, 4, 13.05, 77.75),
                tech(2, 4.8, 40, Set.of(RepairCategory.KEYBOARD), 1000, true, 0, 12.92, 77.61)));
        assertThat(r).extracting(Ranked::technicianId).containsExactly(2L, 1L);
        assertThat(r.get(0).score()).isGreaterThan(r.get(1).score());
    }

    @Test
    void bayesianRatingDampensFewReviews() {
        double oneFiveStar = scorerRating(5.0, 1);
        double manyFourAndHalf = scorerRating(4.5, 50);
        assertThat(manyFourAndHalf).isGreaterThan(oneFiveStar);
    }

    private double scorerRating(double avg, int n) {
        Ranked r = scorer.rank(new Need(DeviceCategory.LAPTOP, Set.of(), null, null),
                List.of(tech(1, avg, n, Set.of(), 1000, true, 0, null, null))).get(0);
        return r.breakdown().get("rating");
    }

    @Test
    void unavailableOrFullTechnicianGetsZeroAvailability() {
        Ranked off = scorer.rank(need, List.of(tech(1, 4, 5, Set.of(), 1000, false, 0, null, null))).get(0);
        Ranked full = scorer.rank(need, List.of(tech(1, 4, 5, Set.of(), 1000, true, 5, null, null))).get(0);
        assertThat(off.breakdown().get("availability")).isZero();
        assertThat(full.breakdown().get("availability")).isZero();
    }

    @Test
    void distanceIsSkippedWhenLocationUnknown() {
        Ranked r = scorer.rank(need, List.of(tech(1, 4, 5, Set.of(), 1000, true, 0, null, null))).get(0);
        assertThat(r.breakdown()).doesNotContainKey("distance");
        assertThat(r.distanceKm()).isNull();
    }

    @Test
    void cheapestCandidateGetsFullCostScore() {
        List<Ranked> r = scorer.rank(need, List.of(
                tech(1, 4, 5, Set.of(), 1000, true, 0, null, null),
                tech(2, 4, 5, Set.of(), 2000, true, 0, null, null)));
        assertThat(r.get(0).breakdown().get("cost")).isEqualTo(1.0);
        assertThat(r.get(1).breakdown().get("cost")).isEqualTo(0.5);
    }

    @Test
    void moreExperienceAndCompletedJobsScoreHigher() {
        Candidate junior = new Candidate(1L, 4, 5, Set.of(), Set.of(DeviceCategory.LAPTOP), 1, 0,
                BigDecimal.valueOf(1000), true, 0, 5, null, null);
        Candidate senior = new Candidate(2L, 4, 5, Set.of(), Set.of(DeviceCategory.LAPTOP), 12, 80,
                BigDecimal.valueOf(1000), true, 0, 5, null, null);
        List<Ranked> r = scorer.rank(need, List.of(junior, senior));
        assertThat(r.get(0).technicianId()).isEqualTo(2L);
        assertThat(r.get(0).breakdown().get("experience")).isEqualTo(1.0);
        assertThat(r.get(1).breakdown().get("experience")).isBetween(0.0, 0.1);
    }

    @Test
    void haversineMatchesKnownDistance() {
        // Bengaluru MG Road to Kempegowda airport is roughly 30 km in a straight line
        assertThat(TechnicianScorer.haversineKm(12.9756, 77.6050, 13.1986, 77.7066)).isCloseTo(27.2, within(1.5));
    }
}
