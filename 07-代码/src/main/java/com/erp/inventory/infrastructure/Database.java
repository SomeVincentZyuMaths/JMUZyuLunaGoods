package com.erp.inventory.infrastructure;

import org.springframework.context.annotation.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

// RTM: FR-05, G01
@Configuration
@Profile("inventory")
public class Database {
    @Bean(destroyMethod="destroy")
    public org.springframework.jdbc.datasource.SingleConnectionDataSource keeper(DataSourceHolder holder) {
        return new org.springframework.jdbc.datasource.SingleConnectionDataSource(holder.url(),true);
    }
    public record DataSourceHolder(String url) {}
    @Bean
    public DataSourceHolder location(@Value("${luna.db:./runtime/luna}") String location){
        return new DataSourceHolder("jdbc:h2:"+location+";LOCK_TIMEOUT=15000");
    }
    @Bean
    public JdbcTemplate jdbc(DataSourceHolder holder, org.springframework.jdbc.datasource.SingleConnectionDataSource keeper) throws Exception {
        keeper.getConnection();
        return new JdbcTemplate(new DriverManagerDataSource(holder.url()));
    }
    @Bean
    public TransactionTemplate transaction(DataSourceTransactionManager manager){
        return new TransactionTemplate(manager);
    }
}
