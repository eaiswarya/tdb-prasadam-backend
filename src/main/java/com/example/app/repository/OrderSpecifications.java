package com.example.app.repository;

import com.example.app.dto.request.OrderSearchCriteria;
import com.example.app.entity.PrasadamOrder;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

public final class OrderSpecifications {

    private OrderSpecifications() {
    }

    public static Specification<PrasadamOrder> matching(Long templeId, OrderSearchCriteria criteria) {
        List<Specification<PrasadamOrder>> specifications = new ArrayList<>();
        specifications.add((root, query, cb) -> cb.equal(root.get("temple").get("id"), templeId));
        if (criteria.collectionDate() != null) {
            specifications.add((root, query, cb) -> cb.equal(root.get("collectionDate"), criteria.collectionDate()));
        }
        if (criteria.status() != null) {
            specifications.add((root, query, cb) -> cb.equal(root.get("status"), criteria.status()));
        }
        if (criteria.phone() != null) {
            specifications.add((root, query, cb) -> cb.equal(root.get("phone"), criteria.phone()));
        }
        if (criteria.asOf() != null) {
            specifications.add((root, query, cb) -> cb.lessThanOrEqualTo(root.get("id"), criteria.asOf()));
        }
        return Specification.allOf(specifications);
    }
}
