package com.fixforward.repairrequest.repository;

import java.util.UUID;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.fixforward.repairrequest.entity.RepairRequest;

public interface RepairRequestRepository
        extends JpaRepository<RepairRequest, UUID> {

    List<RepairRequest> findAllByCustomerIdOrderByCreatedAtDesc(UUID customerId);

    Optional<RepairRequest> findByIdAndCustomerId(UUID id, UUID customerId);
}
