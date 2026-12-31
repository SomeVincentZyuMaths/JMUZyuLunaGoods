package com.erp.inventory.presentation;

import com.erp.inventory.domain.Action;
import com.erp.inventory.domain.Command;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.HashSet;
import java.util.Set;
import static com.erp.common.Problem.require;

// RTM: FR-01, FR-02, FR-03, FR-04, FR-06, V14. Validate the wire shape before normalization.
final class CommandInput {
    private CommandInput(){}
    static Command parse(Action op, JsonNode input){
        require(input!=null && input.isObject(),"需要 JSON 对象");
        var allowed=new HashSet<>(Set.of("documentNo","sku","warehouse","quantity"));
        switch(op){
            case INBOUND -> allowed.addAll(Set.of("unitPrice","supplier"));
            case RESERVE -> allowed.addAll(Set.of("unitPrice","channel"));
            case OUTBOUND, RELEASE -> allowed.add("requestId");
            case COUNT -> allowed.add("expectedVersion");
            case TRANSFER -> { }
            default -> throw new IllegalArgumentException("internal action");
        }
        input.fields().forEachRemaining(field -> {
            String name=field.getKey();
            JsonNode value=field.getValue();
            require(allowed.contains(name),"当前操作不接受该字段");
            require(switch(name){
                case "quantity" -> value.isIntegralNumber() && value.canConvertToInt();
                case "expectedVersion" -> value.isIntegralNumber() && value.canConvertToLong();
                case "unitPrice" -> value.isNumber();
                default -> value.isTextual();
            },"请求字段类型不符");
        });
        return new Command(input.path("documentNo").textValue(),input.path("sku").textValue(),
            input.path("warehouse").textValue(),input.has("quantity")?input.get("quantity").intValue():null,
            input.has("unitPrice")?input.get("unitPrice").decimalValue():null,
            input.path("supplier").textValue(),input.path("channel").textValue(),input.path("requestId").textValue(),
            input.has("expectedVersion")?input.get("expectedVersion").longValue():null);
    }
}
