package com.erp.base;

import com.erp.common.ApiPath;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;
import java.util.*;

// RTM: FR-08, AUX-B2, AUX-B3
@RestController
@Profile("base")
public class BaseController {
    private final BaseService service;
    public BaseController(BaseService s){this.service=s;}
    @GetMapping("/api/base/v1/settings")
    @ApiPath("/api/base/v1/settings")
    public Map<String,Object> settings(){return service.settings();}
    @GetMapping(value="/api/base/v1/audit",produces="application/json")
    @ApiPath("/api/base/v1/audit")
    public byte[] audit(){return service.audit();}
}
