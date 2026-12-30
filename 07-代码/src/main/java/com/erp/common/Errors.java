package com.erp.common;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.*;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import java.util.Map;

// RTM: FR-08
@RestControllerAdvice
public class Errors {
    @ExceptionHandler(Problem.class)
    ResponseEntity<?> problem(Problem e) {
        return ResponseEntity.status(e.status).body(Map.of("error","LUNA_"+e.status,"message",e.getMessage()));
    }
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<?> input() { return problem(new Problem(400, "请检查输入格式及整数数量")); }
    @ExceptionHandler(RestClientResponseException.class)
    ResponseEntity<?> remote(RestClientResponseException e) {
        return ResponseEntity.status(e.getStatusCode()).contentType(MediaType.APPLICATION_JSON).body(e.getResponseBodyAsByteArray());
    }
    @ExceptionHandler(ResourceAccessException.class)
    ResponseEntity<?> offline() { return problem(new Problem(503,"服务暂不可用，请使用原单号重试")); }
}
