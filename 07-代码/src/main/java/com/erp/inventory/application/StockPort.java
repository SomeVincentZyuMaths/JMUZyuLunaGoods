package com.erp.inventory.application;

import com.erp.inventory.domain.*;
import java.util.List;
import java.util.function.Supplier;

// RTM: FR-05, I01
public interface StockPort {
    <T> T atomic(Supplier<T> work);
    Stock stock(String sku,String wh);
    default Balance balance(String sku,String wh){
        Stock s=stock(sku,wh);
        return new Balance(s.onHand(),s.reserved(),s.value());
    }
    List<Movement> history(String doc);
    List<Stock> snapshot();
    void append(Movement m);
}
