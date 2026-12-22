package com.example.app.repository;

import com.example.app.entity.PrasadamOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface OrderRepository extends JpaRepository<PrasadamOrder, Long>, JpaSpecificationExecutor<PrasadamOrder> {

    @Query("select coalesce(max(o.id), 0) from PrasadamOrder o")
    long findMaxId();
}
