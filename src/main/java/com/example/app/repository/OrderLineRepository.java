package com.example.app.repository;

import com.example.app.entity.OrderLine;
import java.time.LocalDate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderLineRepository extends JpaRepository<OrderLine, Long> {

    @Query("""
           select coalesce(sum(l.quantity), 0) from OrderLine l
           where l.item.id = :itemId
             and l.order.collectionDate = :collectionDate
             and l.order.status <> com.example.app.entity.OrderStatus.CANCELLED""")
    long orderedQuantity(@Param("itemId") Long itemId, @Param("collectionDate") LocalDate collectionDate);
}
