package com.example.app.repository;

import com.example.app.entity.PrasadamOrder;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<PrasadamOrder, Long> {
}
