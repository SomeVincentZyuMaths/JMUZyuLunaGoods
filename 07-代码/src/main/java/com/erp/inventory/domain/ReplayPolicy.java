package com.erp.inventory.domain;

import java.util.*;
import static com.erp.common.Problem.check;

// RTM: FR-02, G07, V07
public final class ReplayPolicy {
    private ReplayPolicy(){}
    public static Optional<Movement> lookup(List<Movement> past,Action kind,Command c){
        return past.stream().filter(m->m.action()==kind && Objects.equals(c.requestId(),m.command().requestId()))
            .findFirst().map(m->{
                check(m.command().equals(c),"相同单号的操作参数已改变");
                return m;
            });
    }
}
