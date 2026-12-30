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
    private final List<Pattern> routes;
    private final ObjectMapper mapper;
    public GatewayService(InternalClient client,ObjectMapper mapper) throws java.io.IOException {
        this.client=client;this.mapper=mapper;
        routes=new ClassPathResource("gateway-routes.csv").getContentAsString(StandardCharsets.UTF_8)
            .lines().skip(1).filter(s->!s.isBlank()).map(s->s.split(","))
            .map(cols->Pattern.compile(cols[0]+" "+cols[1].replace("{sku}","[A-Za-z0-9_-]{1,48}")
                .replace("{documentNo}","[A-Za-z0-9_-]{1,48}"))).toList();
    }
    public byte[] forward(String method,String path,String query,byte[] body,boolean bot){
        Problem.require(path.matches("/api/(inventory|procurement|sales|finance|base)/v1/[a-z]+(/[a-zA-Z0-9_-]{1,48})?"),"无效路由或版本");
        Problem.require(query==null || query.matches("warehouse=(MAIN|BOOTH)"),"不支持的查询");
        if(routes.stream().noneMatch(p->p.matcher(method+" "+path).matches()))throw new Problem(404,"路由未开放");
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
