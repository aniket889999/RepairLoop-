package com.repairloop.domain;

import jakarta.persistence.*;

/** A physical device registered by a customer. */
@Entity
@Table(name = "devices")
public class Device extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id")
    private User owner;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "device_model_id")
    private DeviceModel deviceModel;

    @Column(length = 80)
    private String nickname;

    @Column(name = "serial_number", length = 80)
    private String serialNumber;

    @Column(name = "purchase_year")
    private Integer purchaseYear;

    public User getOwner() { return owner; }
    public void setOwner(User owner) { this.owner = owner; }
    public DeviceModel getDeviceModel() { return deviceModel; }
    public void setDeviceModel(DeviceModel deviceModel) { this.deviceModel = deviceModel; }
    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }
    public String getSerialNumber() { return serialNumber; }
    public void setSerialNumber(String serialNumber) { this.serialNumber = serialNumber; }
    public Integer getPurchaseYear() { return purchaseYear; }
    public void setPurchaseYear(Integer purchaseYear) { this.purchaseYear = purchaseYear; }
}
