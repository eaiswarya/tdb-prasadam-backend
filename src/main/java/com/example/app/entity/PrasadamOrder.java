package com.example.app.entity;

import com.example.app.exception.ConflictException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "prasadam_order")
public class PrasadamOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "temple_id")
    private Temple temple;

    private String devoteeName;

    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(name = "collection_counter")
    private CollectionCounter counter;

    private LocalDate collectionDate;

    @Enumerated(EnumType.STRING)
    private OrderStatus status;

    @Column(precision = 12, scale = 2)
    private BigDecimal total;

    private Instant placedAt;

    private Instant cancelledAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderLine> lines = new ArrayList<>();

    protected PrasadamOrder() {
    }

    public PrasadamOrder(
            Temple temple,
            String devoteeName,
            String phone,
            CollectionCounter counter,
            LocalDate collectionDate,
            Instant placedAt) {
        this.temple = temple;
        this.devoteeName = devoteeName;
        this.phone = phone;
        this.counter = counter;
        this.collectionDate = collectionDate;
        this.placedAt = placedAt;
        this.status = OrderStatus.PLACED;
        this.total = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    public void addLine(PrasadamItem item, int quantity) {
        OrderLine line = new OrderLine(this, item, quantity);
        lines.add(line);
        total = total.add(line.getLineTotal());
    }

    public boolean isCancelled() {
        return status == OrderStatus.CANCELLED;
    }

    public void cancel(Instant at, LocalDate today) {
        if (isCancelled()) {
            throw new ConflictException("Order %d is already cancelled".formatted(id));
        }
        if (collectionDate.isBefore(today)) {
            throw new ConflictException("Order %d can no longer be cancelled: collection date %s has passed"
                    .formatted(id, collectionDate));
        }
        this.status = OrderStatus.CANCELLED;
        this.cancelledAt = at;
    }

    public Long getId() {
        return id;
    }

    public Temple getTemple() {
        return temple;
    }

    public String getDevoteeName() {
        return devoteeName;
    }

    public String getPhone() {
        return phone;
    }

    public CollectionCounter getCounter() {
        return counter;
    }

    public LocalDate getCollectionDate() {
        return collectionDate;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public Instant getPlacedAt() {
        return placedAt;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public List<OrderLine> getLines() {
        return lines;
    }
}
