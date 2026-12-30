package com.erp.inventory.infrastructure;

import com.erp.inventory.application.InventoryService;
import com.erp.inventory.domain.*;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;

// RTM: FR-01, FR-02. Fictional data, opt-in only.
@Component
@Profile("inventory")
@ConditionalOnProperty(name="luna.demo",havingValue="true")
public class Showcase implements ApplicationRunner {
    private final InventoryService service;
    public Showcase(InventoryService service){this.service=service;}
    public void run(ApplicationArguments args){
        int[] main={86,156,210,94,32,51}, booth={8,45,75,11,16,23}, price={8,3,2,4,6,15};
        for(int i=0;i<main.length;i++){
            String sku=Goods.ALL.get(i).sku();
            for(String wh:new String[]{"MAIN","BOOTH"}) service.execute(Action.INBOUND,
                new Command("DEMO-"+wh+"-"+i,sku,wh,wh.equals("MAIN")?main[i]:booth[i],BigDecimal.valueOf(price[i]),"鹭岛工坊",null,null),"demo");
        }
        for(int i=0;i<5;i++){
            String sku=Goods.ALL.get(i).sku(), doc="SALE-120"+(i+1);
            service.execute(Action.RESERVE,new Command(doc,sku,"MAIN",i+1,BigDecimal.valueOf(12+3*i),null,"展会现场",null),"demo");
            if(i<3) service.execute(Action.OUTBOUND,new Command(doc,sku,"MAIN",i+1,null),"demo");
        }
    }
}
