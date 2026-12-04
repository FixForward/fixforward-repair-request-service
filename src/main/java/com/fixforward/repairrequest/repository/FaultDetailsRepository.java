package com.fixforward.repairrequest.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.fixforward.repairrequest.entity.FaultDetails;

public interface FaultDetailsRepository
        extends JpaRepository<FaultDetails, UUID> {
}