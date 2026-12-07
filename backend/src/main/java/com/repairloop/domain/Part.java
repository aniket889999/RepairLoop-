package com.repairloop.domain;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import jakarta.persistence.*;

/**
 * Spare part. Spec keys prefixed with {@code fit:} are fitment requirements:
 * {@code fit:battery_connector=L20B4PC1} matches a device model whose specs
 * contain {@code battery_connector=L20B4PC1}.
 */
@Entity
@Table(name = "parts")
public class Part extends BaseEntity {

    public static final String FIT_PREFIX = "fit:";

    @Column(nullable = false, length = 150)
    private String name;

    @Column(name = "part_number", nullable = false, unique = true, length = 60)
    private String partNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private RepairCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "device_category", nullable = false, length = 30)
    private DeviceCategory deviceCategory;

    @Column(length = 60)
    private String brand;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PartQuality quality = PartQuality.COMPATIBLE;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private int stock;

    @Column(name = "supplier_name", length = 100)
    private String supplierName;

    @Column(name = "warranty_months", nullable = false)
    private int warrantyMonths;

    @Column(length = 1000)
    private String description;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "part_specs", joinColumns = @JoinColumn(name = "part_id"))
    @MapKeyColumn(name = "spec_key", length = 60)
    @Column(name = "spec_value", length = 120)
    private Map<String, String> specs = new HashMap<>();

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getPartNumber() { return partNumber; }
    public void setPartNumber(String partNumber) { this.partNumber = partNumber; }
    public RepairCategory getCategory() { return category; }
    public void setCategory(RepairCategory category) { this.category = category; }
    public DeviceCategory getDeviceCategory() { return deviceCategory; }
    public void setDeviceCategory(DeviceCategory deviceCategory) { this.deviceCategory = deviceCategory; }
    public String getBrand() { return brand; }
    public void setBrand(String brand) { this.brand = brand; }
    public PartQuality getQuality() { return quality; }
    public void setQuality(PartQuality quality) { this.quality = quality; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public int getStock() { return stock; }
    public void setStock(int stock) { this.stock = stock; }
    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }
    public int getWarrantyMonths() { return warrantyMonths; }
    public void setWarrantyMonths(int warrantyMonths) { this.warrantyMonths = warrantyMonths; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Map<String, String> getSpecs() { return specs; }
    public void setSpecs(Map<String, String> specs) { this.specs = specs; }
}
