package com.erp.inventory.application;

import com.erp.inventory.domain.*;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import java.util.List;

// RTM: FR-05, V05, V06
@Service
@Profile("inventory")
public class StockQueryService {
    private final StockPort port;
    public StockQueryService(StockPort port){this.port=port;}
    public Stock stock(String sku,String wh){
        Goods.other(wh);
        return Stock.of(Goods.find(sku),wh,port.balance(sku,wh));
    }
    public List<Stock> stocks(){
        return port.snapshot().stream().sorted(java.util.Comparator.comparing(Stock::warehouse).reversed()
            .thenComparing(Stock::sku)).toList();
    }
    public List<Movement> ledger(String doc){return port.history(doc);}
}
