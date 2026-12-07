package com.repairloop.domain;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import jakarta.persistence.*;

/** Catalogue entry for a brand/model, with fitment specs used by compatibility matching. */
@Entity
@Table(name = "device_models")
public class DeviceModel extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private DeviceCategory category;

    @Column(nullable = false, length = 60)
    private String brand;

    @Column(name = "model_name", nullable = false, length = 120)
    private String modelName;

    @Column(name = "release_year")
    private Integer releaseYear;

    /** Approximate price of a comparable new device, in INR. */
    @Column(name = "replacement_cost", nullable = false, precision = 12, scale = 2)
    private BigDecimal replacementCost;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "device_model_specs", joinColumns = @JoinColumn(name = "device_model_id"))
    @MapKeyColumn(name = "spec_key", length = 60)
    @Column(name = "spec_value", length = 120)
    private Map<String, String> specs = new HashMap<>();

    public String displayName() { return brand + " " + modelName; }

    public DeviceCategory getCategory() { return category; }
    public void setCategory(DeviceCategory category) { this.category = category; }
    public String getBrand() { return brand; }
    public void setBrand(String brand) { this.brand = brand; }
    public String getModelName() { return modelName; }
    public void setModelName(String modelName) { this.modelName = modelName; }
    public Integer getReleaseYear() { return releaseYear; }
    public void setReleaseYear(Integer releaseYear) { this.releaseYear = releaseYear; }
    public BigDecimal getReplacementCost() { return replacementCost; }
    public void setReplacementCost(BigDecimal replacementCost) { this.replacementCost = replacementCost; }
    public Map<String, String> getSpecs() { return specs; }
    public void setSpecs(Map<String, String> specs) { this.specs = specs; }
}
