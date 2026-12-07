package com.repairloop.domain;

import jakarta.persistence.*;

/**
 * Rule for the structured diagnosis engine: a symptom (optionally limited to a
 * device category) points to a repair category with a weight. Keywords let the
 * engine also pick the rule up from the free-text description.
 */
@Entity
@Table(name = "diagnosis_rules")
public class DiagnosisRule extends BaseEntity {

    /** Null means the rule applies to every device category. */
    @Enumerated(EnumType.STRING)
    @Column(name = "device_category", length = 30)
    private DeviceCategory deviceCategory;

    @Column(name = "symptom_code", nullable = false, length = 60)
    private String symptomCode;

    @Column(name = "symptom_label", nullable = false, length = 150)
    private String symptomLabel;

    @Enumerated(EnumType.STRING)
    @Column(name = "repair_category", nullable = false, length = 30)
    private RepairCategory repairCategory;

    @Column(nullable = false)
    private int weight;

    /** Comma-separated lowercase keywords. */
    @Column(length = 300)
    private String keywords;

    public DeviceCategory getDeviceCategory() { return deviceCategory; }
    public void setDeviceCategory(DeviceCategory deviceCategory) { this.deviceCategory = deviceCategory; }
    public String getSymptomCode() { return symptomCode; }
    public void setSymptomCode(String symptomCode) { this.symptomCode = symptomCode; }
    public String getSymptomLabel() { return symptomLabel; }
    public void setSymptomLabel(String symptomLabel) { this.symptomLabel = symptomLabel; }
    public RepairCategory getRepairCategory() { return repairCategory; }
    public void setRepairCategory(RepairCategory repairCategory) { this.repairCategory = repairCategory; }
    public int getWeight() { return weight; }
    public void setWeight(int weight) { this.weight = weight; }
    public String getKeywords() { return keywords; }
    public void setKeywords(String keywords) { this.keywords = keywords; }
}
