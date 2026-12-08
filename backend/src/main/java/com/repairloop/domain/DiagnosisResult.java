package com.repairloop.domain;

import jakarta.persistence.*;

/** One ranked finding of the rule-based diagnosis, stored when the request is submitted. */
@Entity
@Table(name = "diagnosis_results")
public class DiagnosisResult extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "repair_request_id")
    private RepairRequest repairRequest;

    @Column(name = "rank_no", nullable = false)
    private int rankNo;

    @Enumerated(EnumType.STRING)
    @Column(name = "repair_category", nullable = false, length = 30)
    private RepairCategory repairCategory;

    @Column(nullable = false)
    private int confidence;

    @Column(nullable = false)
    private double score;

    /** Evidence lines joined with " | ". */
    @Column(nullable = false, length = 1000)
    private String evidence;

    public RepairRequest getRepairRequest() { return repairRequest; }
    public void setRepairRequest(RepairRequest repairRequest) { this.repairRequest = repairRequest; }
    public int getRankNo() { return rankNo; }
    public void setRankNo(int rankNo) { this.rankNo = rankNo; }
    public RepairCategory getRepairCategory() { return repairCategory; }
    public void setRepairCategory(RepairCategory repairCategory) { this.repairCategory = repairCategory; }
    public int getConfidence() { return confidence; }
    public void setConfidence(int confidence) { this.confidence = confidence; }
    public double getScore() { return score; }
    public void setScore(double score) { this.score = score; }
    public String getEvidence() { return evidence; }
    public void setEvidence(String evidence) { this.evidence = evidence; }
}
