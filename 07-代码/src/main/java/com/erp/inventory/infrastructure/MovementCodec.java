package com.erp.inventory.infrastructure;

import com.erp.inventory.domain.Movement;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Profile;

// RTM: FR-05, V06
@Component
@Profile("inventory")
public class MovementCodec {
    private final ObjectMapper mapper;
    public MovementCodec(ObjectMapper mapper){this.mapper=mapper;}
    public Movement decode(String json){
        try {return mapper.readValue(json,Movement.class);}
        catch(JsonProcessingException e){throw new IllegalStateException(e);}
    }
    public String encode(Movement m){
        try {return mapper.writeValueAsString(m);}
        catch(JsonProcessingException e){throw new IllegalStateException(e);}
    }
}
