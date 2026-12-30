package com.erp.inventory.domain;

import java.util.List;
import static com.erp.common.Problem.check;
import static com.erp.inventory.domain.Action.*;

// RTM: FR-03, FR-04, V04
public final class ReservationPolicy {
    private ReservationPolicy(){}
    public static Command held(Command c,List<Movement> history) {
        Command order=history.stream().filter(m->m.action()==RESERVE).findFirst()
            .orElseThrow(()->new com.erp.common.Problem(409,"请先预留此单")).command();
        check(order.sku().equals(c.sku()) && order.warehouse().equals(c.warehouse()),"仓库或商品与原订单不符");
        int used=history.stream().filter(m->m.action()==RELEASE || m.action()==OUTBOUND)
            .mapToInt(m->m.command().quantity()).sum();
        check(c.quantity()<=order.quantity()-used,"超过本单剩余预留");
        return order;
    }
}
