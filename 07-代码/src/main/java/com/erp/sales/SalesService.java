package com.erp.sales;

import com.erp.common.*;
import com.erp.common.Rows.Entry;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.context.annotation.Profile;
import java.util.*;

// RTM: FR-02, FR-03, FR-04, FR-05
@Service
@Profile("sales")
public class SalesService {
    private final InternalClient client;
    private final ObjectMapper mapper;
    public SalesService(InternalClient client,ObjectMapper mapper){this.client=client;this.mapper=mapper;}
    public byte[] send(String action,byte[] body) {
        if(action.equals("reserve")){
            try{
                var json=mapper.readTree(body);
                Problem.require(json!=null && Set.of("校园商店","展会现场","线上预订").contains(json.path("channel").asText("")),"未知销售渠道");
            }catch(java.io.IOException e){throw new Problem(400,"订单格式错误");}
        }
        return client.inventory(action,body);
    }
    public record Order(Rows.Line command,String time,int remaining,int shipped,int cancelled){}
    public List<Order> orders(){
        List<Entry> rows=Rows.movements(client);
        Map<String,int[]> used=new HashMap<>();
        for(Entry e: rows){
            if(e.action().equals("RELEASE") || e.action().equals("OUTBOUND"))
                used.computeIfAbsent(e.command().documentNo(),k->new int[2])[e.action().equals("OUTBOUND")?0:1]+=e.command().quantity();
        }
        return rows.stream().filter(e->e.action().equals("RESERVE")).map(e->{
            int[] v=used.getOrDefault(e.command().documentNo(),new int[2]);
            return new Order(e.command(),e.time(),e.command().quantity()-v[0]-v[1],v[0],v[1]);
        }).toList();
    }
}
