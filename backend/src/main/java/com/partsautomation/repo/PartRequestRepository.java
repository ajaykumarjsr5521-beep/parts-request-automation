package com.partsautomation.repo;

import com.partsautomation.model.PartRequest;
import com.partsautomation.model.RequestStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PartRequestRepository extends JpaRepository<PartRequest, Long> {
    List<PartRequest> findByStatusOrderByCreatedAtDesc(RequestStatus status);
    List<PartRequest> findAllByOrderByCreatedAtDesc();
}
