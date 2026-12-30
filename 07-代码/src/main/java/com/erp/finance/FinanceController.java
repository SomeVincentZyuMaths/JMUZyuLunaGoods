package com.erp.finance;

import com.erp.common.ApiPath;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

// RTM: FR-07, API-17, API-18
@RestController
@Profile("finance")
public class FinanceController {
    private final FinanceService service;
    public FinanceController(FinanceService service){this.service=service;}
    @GetMapping("/api/finance/v1/cost/{documentNo}")
    @ApiPath("/api/finance/v1/cost/{documentNo}")
    public FinanceService.Report cost(@PathVariable String documentNo){return service.cost(documentNo);}
    @GetMapping("/api/finance/v1/summary")
    @ApiPath("/api/finance/v1/summary")
    public FinanceService.Report summary(){return service.summary();}
}
