package com.erp.gateway;

import com.erp.common.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;
import org.springframework.core.io.ClassPathResource;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

// RTM: FR-08, G08
@Service
@Profile("gateway")
public class GatewayService {
    private final InternalClient client;
    private final List<Pattern> routes;
    public GatewayService(InternalClient client) throws java.io.IOException {
        this.client=client;
        routes=new ClassPathResource("gateway-routes.csv").getContentAsString(StandardCharsets.UTF_8)
            .lines().skip(1).filter(s->!s.isBlank()).map(s->s.split(","))
            .map(cols->Pattern.compile(cols[0]+" "+cols[1].replace("{sku}","[A-Za-z0-9_-]{1,48}")
                .replace("{documentNo}","[A-Za-z0-9_-]{1,48}"))).toList();
    }
    public byte[] forward(String method,String path,String query,byte[] body){
        Problem.require(path.matches("/api/(inventory|procurement|sales|finance|base)/v1/[a-z]+(/[a-zA-Z0-9_-]{1,48})?"),"无效路由或版本");
        Problem.require(query==null || query.matches("warehouse=(MAIN|BOOTH)"),"不支持的查询");
        if(routes.stream().noneMatch(p->p.matcher(method+" "+path).matches()))throw new Problem(404,"路由未开放");
        boolean write="POST".equals(method);
        Problem.require(!write || (body!=null && body.length<16384),"无效请求体");
        return client.call(path+(query==null?"":"?"+query),write?body:null);
    }
}
