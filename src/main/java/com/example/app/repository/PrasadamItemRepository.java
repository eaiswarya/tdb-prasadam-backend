package com.example.app.repository;

import com.example.app.entity.PrasadamItem;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PrasadamItemRepository extends JpaRepository<PrasadamItem, Long> {

    List<PrasadamItem> findByTempleIdOrderByNameAsc(Long templeId);

    boolean existsByTempleIdAndNameIgnoreCase(Long templeId, String name);

    boolean existsByTempleIdAndNameIgnoreCaseAndIdNot(Long templeId, String name, Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from PrasadamItem i where i.id in :ids order by i.id")
    List<PrasadamItem> findAllByIdForUpdate(@Param("ids") Collection<Long> ids);
}
