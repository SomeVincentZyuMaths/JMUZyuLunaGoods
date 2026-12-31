package com.erp.inventory.presentation;

import com.erp.common.ApiPath;
import com.fasterxml.jackson.databind.JsonNode;
import com.erp.inventory.application.InventoryService;
import com.erp.inventory.application.StockQueryService;
import com.erp.inventory.domain.*;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;
import java.util.List;

// RTM: FR-01, FR-02, FR-03, FR-04, FR-05, FR-06
@RestController
@Profile("inventory")
public class InventoryController {
    private final InventoryService service;
    private final StockQueryService query;
    public InventoryController(InventoryService service,StockQueryService query){this.service=service;this.query=query;}

    // RTM: FR-01, API-01
    @PostMapping("/api/inventory/v1/inbound")
    @ApiPath("/api/inventory/v1/inbound")
    public Movement inbound(@RequestBody JsonNode cmd, @RequestHeader(value="X-Actor",defaultValue="operator") String actor){
        return service.execute(Action.INBOUND,CommandInput.parse(Action.INBOUND,cmd),actor);
    }

    // RTM: FR-02, API-02
    @PostMapping("/api/inventory/v1/reserve")
    @ApiPath("/api/inventory/v1/reserve")
    public Movement reserve(@RequestBody JsonNode cmd, @RequestHeader(value="X-Actor",defaultValue="operator") String actor){
        return service.execute(Action.RESERVE,CommandInput.parse(Action.RESERVE,cmd),actor);
    }

    // RTM: FR-03, API-03
    @PostMapping("/api/inventory/v1/release")
    @ApiPath("/api/inventory/v1/release")
    public Movement release(@RequestBody JsonNode cmd, @RequestHeader(value="X-Actor",defaultValue="operator") String actor){
        return service.execute(Action.RELEASE,CommandInput.parse(Action.RELEASE,cmd),actor);
    }

    // RTM: FR-04, API-04
    @PostMapping("/api/inventory/v1/outbound")
    @ApiPath("/api/inventory/v1/outbound")
    public Movement outbound(@RequestBody JsonNode cmd, @RequestHeader(value="X-Actor",defaultValue="operator") String actor){
        return service.execute(Action.OUTBOUND,CommandInput.parse(Action.OUTBOUND,cmd),actor);
    }

    // RTM: FR-05, API-05
    @GetMapping("/api/inventory/v1/stock/{sku}")
    @ApiPath("/api/inventory/v1/stock/{sku}")
    public Stock stock(@PathVariable String sku, @RequestParam(defaultValue="MAIN") String warehouse){
        return query.stock(sku,warehouse);
    }

    // RTM: FR-05, API-06
    @GetMapping("/api/inventory/v1/ledger/{documentNo}")
    @ApiPath("/api/inventory/v1/ledger/{documentNo}")
    public List<Movement> ledger(@PathVariable String documentNo){
        return query.ledger(documentNo);
    }

    // RTM: FR-05, API-07
    @GetMapping("/api/inventory/v1/stocks")
    @ApiPath("/api/inventory/v1/stocks")
    public List<Stock> stocks(){
        return query.stocks();
    }

    // RTM: FR-05, API-08
    @GetMapping("/api/inventory/v1/movements")
    @ApiPath("/api/inventory/v1/movements")
    public List<Movement> movements(){
        return query.ledger(null);
    }

    // RTM: FR-06, API-09
    @PostMapping("/api/inventory/v1/count")
    @ApiPath("/api/inventory/v1/count")
    public Movement count(@RequestBody JsonNode cmd, @RequestHeader(value="X-Actor",defaultValue="operator") String actor){
        return service.execute(Action.COUNT,CommandInput.parse(Action.COUNT,cmd),actor);
    }

    // RTM: FR-06, API-10
    @PostMapping("/api/inventory/v1/transfer")
    @ApiPath("/api/inventory/v1/transfer")
    public Movement transfer(@RequestBody JsonNode cmd, @RequestHeader(value="X-Actor",defaultValue="operator") String actor){
        return service.execute(Action.TRANSFER,CommandInput.parse(Action.TRANSFER,cmd),actor);
    }
}
