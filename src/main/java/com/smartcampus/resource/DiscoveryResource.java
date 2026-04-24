package com.smartcampus.resource;

import javax.ws.rs.GET;
import javax.ws.rs.Path;
import javax.ws.rs.Produces;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import java.util.LinkedHashMap;
import java.util.Map;

@Path("/")
@Produces(MediaType.APPLICATION_JSON)
public class DiscoveryResource {

    @GET
    public Response discover() {

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("api",         "Smart Campus Sensor and Room Management API");
        response.put("version",     "1.0.0");
        response.put("status",      "operational");
        response.put("description",
                "RESTful API for managing campus rooms and their deployed sensors. " +
                "Supports CO2 monitors, occupancy trackers, temperature sensors, " +
                "and smart lighting controllers.");
        response.put("contact", "campus-systems@university.ac.uk");

        Map<String, String> resources = new LinkedHashMap<>();
        resources.put("rooms",   "/api/v1/rooms");
        resources.put("sensors", "/api/v1/sensors");
        response.put("resources", resources);

        return Response.ok(response).build();
    }
}