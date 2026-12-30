package com.erp.gateway;

import com.erp.common.*;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

// RTM: FR-08, G08
@Service
@Profile("gateway")
public class GatewayService {
    private final InternalClient client;
    public GatewayService(InternalClient client){this.client=client;}
    public byte[] forward(String method,String path,String query,byte[] body){
        Problem.require(path.matches("/api/(inventory|procurement|sales|finance|base)/v1/[a-z]+(/[a-zA-Z0-9_-]{1,48})?"),"无效路由或版本");
        Problem.require(query==null || query.matches("warehouse=(MAIN|BOOTH)"),"不支持的查询");
        boolean write="POST".equals(method);
        Problem.require(!write || (body!=null && body.length<16384),"无效请求体");
        return client.call(path+(query==null?"":"?"+query),write?body:null);
    }
}
