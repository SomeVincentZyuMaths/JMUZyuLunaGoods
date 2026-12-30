package com.erp.common;

import org.springframework.web.bind.annotation.*;
import org.springframework.beans.factory.annotation.Value;
import java.util.Map;

// RTM: FR-08, NFR-04
@RestController
public class HealthController {
    @GetMapping("/health")
    public Map<String,String> health(@Value("${spring.profiles.active:inventory}") String service) {
        return Map.of("service",service,"status","up");
    }
}
