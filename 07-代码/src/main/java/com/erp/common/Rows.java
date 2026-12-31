package com.erp.common;

import java.util.*;
import java.math.BigDecimal;

// RTM: FR-07, G02 — read DTOs independent of inventory classes.
public final class Rows {
    private Rows(){}
    @com.fasterxml.jackson.annotation.JsonIgnoreProperties("expectedVersion")
    public record Line(String documentNo,String sku,String warehouse,int quantity,BigDecimal unitPrice,String supplier,String channel,String requestId){}
    public record Entry(String action,Line command,Map<String,Object> before,Map<String,Object> after,
                        BigDecimal cost, BigDecimal revenue,String operator,String time){}
    public static List<Entry> movements(InternalClient client){return List.of(client.read("movements",Entry[].class));}
}
