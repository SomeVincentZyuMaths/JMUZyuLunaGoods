package com.erp.procurement;

import com.erp.common.ApiPath;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;
import java.util.List;

// RTM: FR-01, API-11, API-12
@RestController
@Profile("procurement")
public class PurchaseController {
    private final PurchaseService service;
    public PurchaseController(PurchaseService s){this.service=s;}
    @GetMapping("/api/procurement/v1/suppliers")
    @ApiPath("/api/procurement/v1/suppliers")
    public List<String> suppliers(){return service.suppliers();}
    @PostMapping(value="/api/procurement/v1/receive",produces="application/json")
    @ApiPath("/api/procurement/v1/receive")
    public byte[] receive(@RequestBody byte[] body){return service.receive(body);}
}
