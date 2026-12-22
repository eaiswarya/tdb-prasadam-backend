package com.example.app.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;

@Entity
@Table(name = "prasadam_item")
public class PrasadamItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "temple_id")
    private Temple temple;

    private String name;

    @Column(precision = 12, scale = 2)
    private BigDecimal price;

    private boolean active;

    private Integer dailyLimit;

    protected PrasadamItem() {
    }

    public PrasadamItem(Temple temple, String name, BigDecimal price, boolean active, Integer dailyLimit) {
        this.temple = temple;
        update(name, price, active, dailyLimit);
    }

    public final void update(String name, BigDecimal price, boolean active, Integer dailyLimit) {
        this.name = name.strip();
        this.price = price.setScale(2, RoundingMode.HALF_UP);
        this.active = active;
        this.dailyLimit = dailyLimit;
    }

    public boolean hasDailyLimit() {
        return dailyLimit != null;
    }

    public boolean exceedsDailyLimit(long alreadyOrdered, int requested) {
        return hasDailyLimit() && alreadyOrdered + requested > dailyLimit;
    }

    public boolean belongsTo(Temple other) {
        return temple.getId().equals(other.getId());
    }

    public Long getId() {
        return id;
    }

    public Temple getTemple() {
        return temple;
    }

    public String getName() {
        return name;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public boolean isActive() {
        return active;
    }

    public Integer getDailyLimit() {
        return dailyLimit;
    }
}
