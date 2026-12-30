package com.erp.procurement;

import com.erp.common.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.context.annotation.Profile;
import java.util.List;

// RTM: FR-01, I03
@Service
@Profile("procurement")
public class PurchaseService {
    private final InternalClient client;
    private final ObjectMapper mapper;
    public PurchaseService(InternalClient client,ObjectMapper mapper){this.client=client;this.mapper=mapper;}
    public List<String> suppliers(){return List.of("鹭岛工坊","嘉庚印务","月海文创");}
    public byte[] receive(byte[] body){
        try{
            var json=mapper.readTree(body);
            Problem.require(json!=null && suppliers().contains(json.path("supplier").asText("")),"请选择已登记供应商");
            return client.inventory("inbound",body);
        }catch(java.io.IOException e){throw new Problem(400,"采购单格式错误");}
    }
}
