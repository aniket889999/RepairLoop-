package com.repairloop.domain;

import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.Set;

import jakarta.persistence.*;

@Entity
@Table(name = "technicians")
public class Technician extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", unique = true)
    private User user;

    @Column(name = "business_name", nullable = false, length = 120)
    private String businessName;

    @Column(length = 1000)
    private String bio;

    @Column(length = 80)
    private String city;

    private Double latitude;
    private Double longitude;

    @Column(name = "years_experience", nullable = false)
    private int yearsExperience;

    @Column(name = "labour_rate", nullable = false, precision = 10, scale = 2)
    private BigDecimal labourRate = BigDecimal.valueOf(500);

    @Column(nullable = false)
    private boolean available = true;

    @Column(name = "max_active_jobs", nullable = false)
    private int maxActiveJobs = 5;

    @Column(nullable = false)
    private boolean verified;

    @Column(name = "avg_rating", nullable = false)
    private double avgRating;

    @Column(name = "rating_count", nullable = false)
    private int ratingCount;

    @Column(name = "completed_jobs", nullable = false)
    private int completedJobs;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "technician_skills", joinColumns = @JoinColumn(name = "technician_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "skill", length = 30)
    private Set<RepairCategory> skills = EnumSet.noneOf(RepairCategory.class);

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "technician_device_categories", joinColumns = @JoinColumn(name = "technician_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "device_category", length = 30)
    private Set<DeviceCategory> deviceCategories = EnumSet.noneOf(DeviceCategory.class);

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public String getBusinessName() { return businessName; }
    public void setBusinessName(String businessName) { this.businessName = businessName; }
    public String getBio() { return bio; }
    public void setBio(String bio) { this.bio = bio; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }
    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }
    public int getYearsExperience() { return yearsExperience; }
    public void setYearsExperience(int yearsExperience) { this.yearsExperience = yearsExperience; }
    public BigDecimal getLabourRate() { return labourRate; }
    public void setLabourRate(BigDecimal labourRate) { this.labourRate = labourRate; }
    public boolean isAvailable() { return available; }
    public void setAvailable(boolean available) { this.available = available; }
    public int getMaxActiveJobs() { return maxActiveJobs; }
    public void setMaxActiveJobs(int maxActiveJobs) { this.maxActiveJobs = maxActiveJobs; }
    public boolean isVerified() { return verified; }
    public void setVerified(boolean verified) { this.verified = verified; }
    public double getAvgRating() { return avgRating; }
    public void setAvgRating(double avgRating) { this.avgRating = avgRating; }
    public int getRatingCount() { return ratingCount; }
    public void setRatingCount(int ratingCount) { this.ratingCount = ratingCount; }
    public int getCompletedJobs() { return completedJobs; }
    public void setCompletedJobs(int completedJobs) { this.completedJobs = completedJobs; }
    public Set<RepairCategory> getSkills() { return skills; }
    public void setSkills(Set<RepairCategory> skills) { this.skills = skills; }
    public Set<DeviceCategory> getDeviceCategories() { return deviceCategories; }
    public void setDeviceCategories(Set<DeviceCategory> deviceCategories) { this.deviceCategories = deviceCategories; }
}
