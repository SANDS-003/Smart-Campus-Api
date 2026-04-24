package com.smartcampus.resource;

import com.smartcampus.data.DataStore;
import com.smartcampus.exception.LinkedResourceNotFoundException;
import com.smartcampus.model.Room;
import com.smartcampus.model.Sensor;

import javax.ws.rs.Consumes;
import javax.ws.rs.GET;
import javax.ws.rs.NotFoundException;
import javax.ws.rs.POST;
import javax.ws.rs.Path;
import javax.ws.rs.PathParam;
import javax.ws.rs.Produces;
import javax.ws.rs.QueryParam;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Path("/sensors")
@Produces(MediaType.APPLICATION_JSON)
public class SensorResource {

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    public Response registerSensor(Sensor sensor) {

        if (sensor == null || sensor.getId() == null || sensor.getId().trim().isEmpty()) {
            return buildError(400, "Bad Request", "Request body must include a non-empty 'id' field.");
        }

        if (DataStore.getSensor(sensor.getId()) != null) {
            return buildError(409, "Conflict",
                    "A sensor with ID '" + sensor.getId() + "' is already registered.");
        }

        if (sensor.getRoomId() == null || sensor.getRoomId().trim().isEmpty()) {
            return buildError(400, "Bad Request",
                    "A 'roomId' is required. Every sensor must be deployed inside a campus room.");
        }

        Room parentRoom = DataStore.getRoom(sensor.getRoomId());
        if (parentRoom == null) {
            throw new LinkedResourceNotFoundException(
                    "Cannot register sensor '" + sensor.getId() + "'. " +
                    "The roomId '" + sensor.getRoomId() + "' does not exist. " +
                    "Register the room first.");
        }

        if (sensor.getStatus() == null || sensor.getStatus().trim().isEmpty()) {
            sensor.setStatus("ACTIVE");
        }

        DataStore.putSensor(sensor);
        parentRoom.getSensorIds().add(sensor.getId());

        URI location = URI.create("/api/v1/sensors/" + sensor.getId());
        return Response.created(location).entity(sensor).build();
    }

    @GET
    public Response getSensors(@QueryParam("type") String type) {

        List<Sensor> result = new ArrayList<>(DataStore.getSensors().values());

        if (type != null && !type.trim().isEmpty()) {
            result = result.stream()
                    .filter(s -> type.equalsIgnoreCase(s.getType()))
                    .collect(Collectors.toList());
        }

        return Response.ok(result).build();
    }

    @Path("{sensorId}/readings")
    public SensorReadingResource getReadingResource(@PathParam("sensorId") String sensorId) {

        Sensor sensor = DataStore.getSensor(sensorId);
        if (sensor == null) {
            throw new NotFoundException(
                    "No sensor with ID '" + sensorId + "' exists in the campus system.");
        }

        return new SensorReadingResource(sensorId);
    }

    private Response buildError(int status, String error, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status",  status);
        body.put("error",   error);
        body.put("message", message);
        return Response.status(status).entity(body).build();
    }
}