package com.fixforward.repairrequest.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.fixforward.repairrequest.entity.RepairRequest;

public interface RepairRequestRepository
        extends JpaRepository<RepairRequest, UUID> {
}