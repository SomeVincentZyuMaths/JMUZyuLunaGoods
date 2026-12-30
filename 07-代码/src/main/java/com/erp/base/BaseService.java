package com.erp.base;

import com.erp.common.InternalClient;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import java.util.*;

// RTM: FR-08, G05
@Service
@Profile("base")
public class BaseService {
    private final InternalClient client;
    public BaseService(InternalClient c){client=c;}
    public Map<String,Object> settings(){return Map.of("warehouses",Map.of("MAIN","工作室总仓","BOOTH","展会摊位"),
        "operator","演示店员","roles",List.of("operator","bot-read"));}
    public byte[] audit(){return client.inventory("movements",null);}
}
