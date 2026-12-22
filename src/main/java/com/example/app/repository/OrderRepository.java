package com.example.app.repository;

import com.example.app.entity.PrasadamOrder;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.time.LocalDate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderRepository extends JpaRepository<PrasadamOrder, Long>, JpaSpecificationExecutor<PrasadamOrder> {

    @Query("select coalesce(max(o.id), 0) from PrasadamOrder o")
    long findMaxId();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from PrasadamOrder o where o.id = :id")
    Optional<PrasadamOrder> findByIdForUpdate(@Param("id") Long id);

    @Query("""
           select coalesce(sum(l.quantity), 0) from PrasadamOrder o join o.lines l
           where o.temple.id = :templeId
             and o.collectionDate = :collectionDate
             and o.status <> com.example.app.entity.OrderStatus.CANCELLED
             and l.item.id = :itemId""")
    long orderedQuantity(
            @Param("templeId") Long templeId,
            @Param("collectionDate") LocalDate collectionDate,
            @Param("itemId") Long itemId);
}
