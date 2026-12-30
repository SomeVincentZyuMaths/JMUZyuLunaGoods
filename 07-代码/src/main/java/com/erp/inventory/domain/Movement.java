package com.erp.inventory.domain;

import java.math.BigDecimal;
import java.time.Instant;

// RTM: FR-05, FR-07, G05, G06
public record Movement(Action action, Command command, Balance before, Balance after,
                       BigDecimal cost, BigDecimal revenue, String operator, Instant time) {}
