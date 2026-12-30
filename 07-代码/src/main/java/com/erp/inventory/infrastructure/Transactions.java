package com.erp.inventory.infrastructure;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.transaction.annotation.EnableTransactionManagement;

// RTM: FR-06, I05 — register AFTER_COMMIT listeners when using explicit templates.
@Configuration
@Profile("inventory")
@EnableTransactionManagement
public class Transactions {}
