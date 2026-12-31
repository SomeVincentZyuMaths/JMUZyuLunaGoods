package com.erp.inventory.domain;

import java.math.BigDecimal;

// RTM: FR-05, V05
public record Stock(String sku,String name,String category,String warehouse,int onHand,int reserved,int available,
                    BigDecimal value,int threshold,boolean low,long version) {
    public static Stock of(Goods g,String wh,Balance b,long version){
        return new Stock(g.sku(),g.name(),g.category(),wh,b.onHand(),b.reserved(),b.available(),
            b.value(),g.threshold(),b.available()<=g.threshold(),version);
    }
}
