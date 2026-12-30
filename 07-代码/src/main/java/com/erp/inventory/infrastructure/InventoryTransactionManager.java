package com.erp.inventory.infrastructure;

import org.springframework.context.annotation.*;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.core.JdbcTemplate;

// RTM: FR-06, I01
@Configuration
@Profile("inventory")
public class InventoryTransactionManager {
    @Bean public DataSourceTransactionManager inventoryTransactions(JdbcTemplate db){
        return new DataSourceTransactionManager(db.getDataSource());
    }
}
