package com.erp.finance;

import com.erp.common.*;
import com.erp.common.Rows.Entry;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import java.util.*;
import java.math.BigDecimal;

// RTM: FR-07, G04, I04, ADR-005
@Service
@Profile("finance")
public class FinanceService {
    private final InternalClient client;
    public FinanceService(InternalClient client){this.client=client;}
    public record Report(int shipments,long units,BigDecimal revenue,BigDecimal cost,BigDecimal profit,BigDecimal purchases){}
    public Report cost(String doc){
        Problem.require(doc.matches("[A-Za-z0-9_-]{1,48}"),"无效单号");
        var result=summarize(List.of(client.read("ledger/"+doc,Entry[].class)));
        if(result.shipments()==0)throw new Problem(404,"未找到已发货的单据");
        return result;
    }
    public Report summary(){return summarize(Rows.movements(client));}
    // RTM: FR-07 — aggregate the historical allocation, never the current cost.
    public static Report summarize(List<Entry> rows){
        BigDecimal revenue=BigDecimal.ZERO,cost=BigDecimal.ZERO,purchases=BigDecimal.ZERO;
        int n=0;
        long units=0L;
        for(Entry item:rows){
            if("INBOUND".equals(item.action()))purchases=purchases.add(item.cost());
            if(!"OUTBOUND".equals(item.action()))continue;
            n++; units=Math.addExact(units,item.command().quantity());
            revenue=revenue.add(item.revenue());cost=cost.add(item.cost());
        }
        return new Report(n,units,revenue,cost,revenue.subtract(cost),purchases);
    }
}
