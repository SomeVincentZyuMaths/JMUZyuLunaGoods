package com.erp.common;

import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.client.RestClient;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import java.util.Map;

// RTM: FR-08, G02, G03
@Component
public class InternalClient {
    private static final Map<String,Integer> PORTS=Map.of("inventory",1,"procurement",2,"sales",3,"finance",4,"base",5);
    private final RestClient http;
    private final int base;
    private final Map<String,String> outbound=new java.util.HashMap<>();
    public InternalClient(@Value("${luna.base:18700}") int base,@Value("${luna.outbound:}") String keys,
                          @Value("${spring.profiles.active:inventory}") String profile){
        this.base=base;
        for(String entry:keys.split(",")){
            String[] binding=entry.split(":");
            if(binding.length==2)outbound.put(binding[0],binding[1]);
        }
        SimpleClientHttpRequestFactory factory=new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2000); factory.setReadTimeout(15000);
        http=RestClient.builder().requestFactory(factory)
            .defaultHeader("X-Service",profile).defaultHeader("X-Actor",profile+"-operator").build();
    }
    private String key(String path){
        String token=outbound.get(path.split("/")[2]);
        if(token==null) throw new Problem(503,"内部路由未授权");
        return token;
    }
    private String url(String path){
        Integer port=PORTS.get(path.split("/")[2]);
        Problem.require(port!=null,"服务不存在");
        return "http://127.0.0.1:"+(base+port)+path;
    }
    public byte[] call(String path,byte[] body){
        if(body==null) return http.get().uri(url(path)).header("X-Luna-Key",key(path)).retrieve().body(byte[].class);
        return http.post().uri(url(path)).header("X-Luna-Key",key(path)).contentType(MediaType.APPLICATION_JSON).body(body).retrieve().body(byte[].class);
    }
    public byte[] inventory(String name,byte[] body){return call("/api/inventory/v1/"+name,body);}
    public <T> T read(String name,Class<T> type){
        String path="/api/inventory/v1/"+name;
        return http.get().uri(url(path)).header("X-Luna-Key",key(path)).retrieve().body(type);
    }
}
