package com.erp.inventory.application;

import com.erp.inventory.domain.*;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.erp.common.Problem.*;

// RTM: FR-01, FR-02, FR-03, FR-04, FR-05, FR-06, G07
@Service
@Profile("inventory")
public class InventoryService {
    private final StockPort port;
    private final InventoryPolicy policy=new InventoryPolicy();
    public InventoryService(StockPort port){this.port=port;}

    // RTM: FR-02, V03, V07 — transaction lock precedes both deduplication and balance reads.
    public Movement execute(Action action, Command input, String actor) {
        Command c=input.normalized(action);
        return port.atomic(()->{
            var history=port.history(c.documentNo());
            var previous=ReplayPolicy.lookup(history,action,c);
            if(previous.isPresent()) return previous.get();
            // RTM: FR-06, V13. Replay first. A successful count advances its own version.
            var row=port.stock(c.sku(),c.warehouse());
            if(action==Action.COUNT) check(row.version()==c.expectedVersion(),"盘点期间库存已变动，请刷新后重新清点");
            var current=new Balance(row.onHand(),row.reserved(),row.value());
            var result=policy.apply(action,c,current,history,actor);
            port.append(result);
            if (action==Action.TRANSFER) port.append(policy.arrival(result,port.balance(c.sku(),Goods.other(c.warehouse()))));
            return result;
        });
    }
}
