package com.erp.sales;

import com.erp.common.ApiPath;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;
import java.util.List;

// RTM: FR-02, FR-03, FR-04, FR-05
@RestController
@Profile("sales")
public class SalesController {
    private final SalesService service;
    public SalesController(SalesService s){this.service=s;}
    @PostMapping(value="/api/sales/v1/orders",produces="application/json")
    @ApiPath("/api/sales/v1/orders")
    public byte[] place(@RequestBody byte[] body){return service.send("reserve",body);}
    @PostMapping(value="/api/sales/v1/cancel",produces="application/json")
    @ApiPath("/api/sales/v1/cancel")
    public byte[] cancel(@RequestBody byte[] body){return service.send("release",body);}
    @PostMapping(value="/api/sales/v1/ship",produces="application/json")
    @ApiPath("/api/sales/v1/ship")
    public byte[] ship(@RequestBody byte[] body){return service.send("outbound",body);}
    @GetMapping("/api/sales/v1/orders")
    @ApiPath("/api/sales/v1/orders")
    public List<SalesService.Order> orders(){return service.orders();}
}
