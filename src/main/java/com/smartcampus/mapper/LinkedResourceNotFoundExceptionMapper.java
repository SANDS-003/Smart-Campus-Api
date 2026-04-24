package com.smartcampus.mapper;

import com.smartcampus.exception.LinkedResourceNotFoundException;

import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import javax.ws.rs.ext.ExceptionMapper;
import javax.ws.rs.ext.Provider;
import java.util.LinkedHashMap;
import java.util.Map;

@Provider
public class LinkedResourceNotFoundExceptionMapper
        implements ExceptionMapper<LinkedResourceNotFoundException> {

    @Override
    public Response toResponse(LinkedResourceNotFoundException ex) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status",     422);
        body.put("error",      "Unprocessable Entity");
        body.put("message",    ex.getMessage());
        body.put("resolution", "Check that 'roomId' refers to a registered room. Use GET /api/v1/rooms.");
        return Response.status(422)
                .entity(body).type(MediaType.APPLICATION_JSON).build();
    }
}