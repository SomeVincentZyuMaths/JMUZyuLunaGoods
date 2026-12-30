package com.erp.finance;

import org.springframework.jdbc.core.JdbcTemplate;
import com.erp.common.Rows.Entry;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;

// Historical baseline for the isolated in-memory migration test. No Spring registration.
public class LegacyCostReader {
    private final JdbcTemplate db;
    private final ObjectMapper mapper;
    public LegacyCostReader(JdbcTemplate db,ObjectMapper mapper){this.db=db;this.mapper=mapper;}
    public BigDecimal cost(String doc){
        return db.queryForList("select payload from entries where doc=? and kind='OUTBOUND'",String.class,doc)
            .stream().map(this::amount).reduce(BigDecimal.ZERO,BigDecimal::add);
    }
    private BigDecimal amount(String raw){
        try {return mapper.readValue(raw,Entry.class).cost();}
        catch(java.io.IOException e){throw new IllegalStateException(e);}
    }
}
