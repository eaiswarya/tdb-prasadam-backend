package com.example.app.repository;

import com.example.app.entity.PrasadamOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface OrderRepository extends JpaRepository<PrasadamOrder, Long>, JpaSpecificationExecutor<PrasadamOrder> {
}
