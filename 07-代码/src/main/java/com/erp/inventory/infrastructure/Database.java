package com.erp.inventory.infrastructure;

import org.springframework.context.annotation.*;
import org.springframework.beans.factory.annotation.Value;
import org.h2.jdbcx.JdbcConnectionPool;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

// RTM: FR-05, G01
@Configuration
@Profile("inventory")
public class Database {
    @Bean(destroyMethod="dispose")
    public JdbcConnectionPool pool(@Value("${luna.db:./runtime/luna}") String location){
        JdbcConnectionPool pool=JdbcConnectionPool.create("jdbc:h2:"+location+";LOCK_TIMEOUT=15000;WRITE_DELAY=0","","");
        pool.setMaxConnections(16);
        return pool;
    }
    @Bean
    public JdbcTemplate jdbc(JdbcConnectionPool pool){
        return new JdbcTemplate(pool);
    }
    @Bean
    public TransactionTemplate transaction(DataSourceTransactionManager manager){
        return new TransactionTemplate(manager);
    }
}
