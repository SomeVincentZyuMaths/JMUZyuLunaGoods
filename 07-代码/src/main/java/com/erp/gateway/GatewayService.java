package com.erp.gateway;

import com.erp.common.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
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
    private record Route(Pattern pattern,boolean external){}
    private final List<Route> routes;
    private final ObjectMapper mapper;
    public GatewayService(InternalClient client,ObjectMapper mapper) throws java.io.IOException {
        this.client=client;this.mapper=mapper;
        routes=new ClassPathResource("gateway-routes.csv").getContentAsString(StandardCharsets.UTF_8)
            .lines().skip(1).filter(s->!s.isBlank()).map(s->s.split(","))
            .map(cols->new Route(Pattern.compile(cols[0]+" "+cols[1].replace("{sku}","[A-Za-z0-9_-]{1,48}")
                .replace("{documentNo}","[A-Za-z0-9_-]{1,48}")),
                    Arrays.asList(cols[4].split("/")).contains("session"))).toList();
    }
    public byte[] forward(String method,String path,String query,byte[] body,boolean bot){
        Problem.require(path.matches("/api/(inventory|procurement|sales|finance|base)/v1/[a-z]+(/[a-zA-Z0-9_-]{1,48})?"),"无效路由或版本");
        Problem.require(query==null || query.matches("warehouse=(MAIN|BOOTH)"),"不支持的查询");
        var route=routes.stream().filter(r->r.pattern().matcher(method+" "+path).matches()).findFirst()
            .orElseThrow(()->new Problem(404,"路由未开放"));
        if(!route.external())throw new Problem(403,"库存内部操作请通过采购或销售入口办理");
        boolean write="POST".equals(method);
        Problem.require(!write || (body!=null && body.length<16384),"无效请求体");
        byte[] result=client.call(path+(query==null?"":"?"+query),write?body:null);
        if(!bot) return result;
        // RTM: FR-08, G03 — never forward inventory valuation to a bot.
        try{
            var tree=mapper.readTree(result);
            if(tree.isArray())tree.forEach(row->redact((ObjectNode)row));
            else redact((ObjectNode)tree);
            return mapper.writeValueAsBytes(tree);
        }catch(java.io.IOException e){throw new Problem(503,"库存格式异常");}
    }
    private void redact(ObjectNode row){
        row.retain("sku","name","warehouse","available","low","threshold");
    }
}
