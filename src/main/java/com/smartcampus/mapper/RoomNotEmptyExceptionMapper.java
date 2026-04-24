package com.smartcampus.mapper;

import com.smartcampus.exception.RoomNotEmptyException;

import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import javax.ws.rs.ext.ExceptionMapper;
import javax.ws.rs.ext.Provider;
import java.util.LinkedHashMap;
import java.util.Map;

@Provider
public class RoomNotEmptyExceptionMapper implements ExceptionMapper<RoomNotEmptyException> {

    @Override
    public Response toResponse(RoomNotEmptyException ex) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status",     409);
        body.put("error",      "Conflict");
        body.put("message",    ex.getMessage());
        body.put("resolution", "Decommission all sensors in this room before deleting it.");
        return Response.status(Response.Status.CONFLICT)
                .entity(body).type(MediaType.APPLICATION_JSON).build();
    }
}