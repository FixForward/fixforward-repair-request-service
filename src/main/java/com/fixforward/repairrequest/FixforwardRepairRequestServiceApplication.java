package com.fixforward.repairrequest;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Entry point for the FixForward Repair Request Service.
 */
@SpringBootApplication
@EnableScheduling
public class FixforwardRepairRequestServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(FixforwardRepairRequestServiceApplication.class, args);
    }
}
