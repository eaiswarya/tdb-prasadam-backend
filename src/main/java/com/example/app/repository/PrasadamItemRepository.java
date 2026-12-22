package com.example.app.repository;

import com.example.app.entity.PrasadamItem;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PrasadamItemRepository extends JpaRepository<PrasadamItem, Long> {

    List<PrasadamItem> findByTempleIdOrderByNameAsc(Long templeId);

    boolean existsByTempleIdAndNameIgnoreCase(Long templeId, String name);

    boolean existsByTempleIdAndNameIgnoreCaseAndIdNot(Long templeId, String name, Long id);
}
