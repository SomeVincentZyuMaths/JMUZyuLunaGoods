package com.erp.gateway;

import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpServletRequest;

// RTM: FR-08, G03
@RestController
@Profile("gateway")
public class GatewayController {
    private final GatewayService service;
    public GatewayController(GatewayService service){this.service=service;}
    @RequestMapping(value="/api/**",method={RequestMethod.GET,RequestMethod.POST},produces="application/json")
    public byte[] route(HttpServletRequest req,@RequestBody(required=false) byte[] body){
        return service.forward(req.getMethod(),req.getRequestURI(),req.getQueryString(),body,req.getHeader("Authorization")!=null);
    }
}
