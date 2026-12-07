package com.repairloop.domain;

import jakarta.persistence.*;

/** Explicit device-model / part compatibility record. */
@Entity
@Table(name = "compatibility",
        uniqueConstraints = @UniqueConstraint(name = "uk_compat_model_part", columnNames = {"device_model_id", "part_id"}))
public class Compatibility extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "device_model_id")
    private DeviceModel deviceModel;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "part_id")
    private Part part;

    /** True when confirmed by an admin or a completed repair. */
    @Column(nullable = false)
    private boolean verified;

    @Column(length = 300)
    private String notes;

    public DeviceModel getDeviceModel() { return deviceModel; }
    public void setDeviceModel(DeviceModel deviceModel) { this.deviceModel = deviceModel; }
    public Part getPart() { return part; }
    public void setPart(Part part) { this.part = part; }
    public boolean isVerified() { return verified; }
    public void setVerified(boolean verified) { this.verified = verified; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
