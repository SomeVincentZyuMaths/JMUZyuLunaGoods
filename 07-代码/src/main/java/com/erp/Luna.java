package com.erp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;

// RTM: FR-08
@SpringBootApplication(exclude = DataSourceAutoConfiguration.class)
public class Luna {
    public static void main(String[] args) { SpringApplication.run(Luna.class, args); }
}
