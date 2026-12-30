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
    public InternalClient(@Value("${luna.base:18700}") int base,@Value("${luna.key}") String key,
                          @Value("${spring.profiles.active:inventory}") String profile){
        this.base=base;
        SimpleClientHttpRequestFactory factory=new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2000); factory.setReadTimeout(15000);
        http=RestClient.builder().requestFactory(factory).defaultHeader("X-Luna-Key",key)
            .defaultHeader("X-Service",profile).defaultHeader("X-Actor",profile+"-operator").build();
    }
    private String url(String path){
        Integer port=PORTS.get(path.split("/")[2]);
        Problem.require(port!=null,"服务不存在");
        return "http://127.0.0.1:"+(base+port)+path;
    }
    public byte[] call(String path,byte[] body){
        if(body==null) return http.get().uri(url(path)).retrieve().body(byte[].class);
        return http.post().uri(url(path)).contentType(MediaType.APPLICATION_JSON).body(body).retrieve().body(byte[].class);
    }
    public byte[] inventory(String name,byte[] body){return call("/api/inventory/v1/"+name,body);}
    public <T> T read(String name,Class<T> type){
        return http.get().uri(url("/api/inventory/v1/"+name)).retrieve().body(type);
    }
}
