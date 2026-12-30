package com.erp.inventory.infrastructure;

import com.erp.inventory.domain.*;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import java.util.concurrent.atomic.AtomicLong;

// RTM: FR-05, I05
@Component
@Profile("inventory")
public class LowStockObserver {
    private final AtomicLong notices=new AtomicLong();
    @TransactionalEventListener
    public void onCommit(Movement e){
        int line=Goods.find(e.command().sku()).threshold();
        if(e.before().available()>line && e.after().available()<=line) notices.incrementAndGet();
    }
    public long count(){return notices.get();}
}
