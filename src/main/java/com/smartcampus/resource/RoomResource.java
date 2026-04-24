package com.smartcampus.resource;

import com.smartcampus.data.DataStore;
import com.smartcampus.exception.RoomNotEmptyException;
import com.smartcampus.model.Room;

import javax.ws.rs.Consumes;
import javax.ws.rs.DELETE;
import javax.ws.rs.GET;
import javax.ws.rs.POST;
import javax.ws.rs.Path;
import javax.ws.rs.PathParam;
import javax.ws.rs.Produces;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

@Path("/rooms")
@Produces(MediaType.APPLICATION_JSON)
public class RoomResource {

    @GET
    public Response getAllRooms() {
        return Response.ok(new ArrayList<>(DataStore.getRooms().values())).build();
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    public Response createRoom(Room room) {

        if (room == null || room.getId() == null || room.getId().trim().isEmpty()) {
            return buildError(400, "Bad Request", "Request body must include a non-empty 'id' field.");
        }

        if (DataStore.getRoom(room.getId()) != null) {
            return buildError(409, "Conflict",
                    "A room with ID '" + room.getId() + "' is already registered.");
        }

        if (room.getSensorIds() == null) {
            room.setSensorIds(new ArrayList<>());
        }

        DataStore.putRoom(room);
        URI location = URI.create("/api/v1/rooms/" + room.getId());
        return Response.created(location).entity(room).build();
    }

    @GET
    @Path("/{roomId}")
    public Response getRoomById(@PathParam("roomId") String roomId) {

        Room room = DataStore.getRoom(roomId);
        if (room == null) {
            return buildError(404, "Not Found",
                    "No room with ID '" + roomId + "' exists in the campus system.");
        }
        return Response.ok(room).build();
    }

    @DELETE
    @Path("/{roomId}")
    public Response deleteRoom(@PathParam("roomId") String roomId) {

        Room room = DataStore.getRoom(roomId);
        if (room == null) {
            return buildError(404, "Not Found",
                    "No room with ID '" + roomId + "' exists in the campus system.");
        }

        if (room.getSensorIds() != null && !room.getSensorIds().isEmpty()) {
            throw new RoomNotEmptyException(
                    "Room '" + roomId + "' cannot be decommissioned. It still has " +
                    room.getSensorIds().size() + " sensor(s) deployed: " +
                    room.getSensorIds() + ". Decommission all sensors first.");
        }

        DataStore.removeRoom(roomId);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status",  "decommissioned");
        body.put("roomId",  roomId);
        body.put("message", "Room '" + roomId + "' has been successfully removed.");
        return Response.ok(body).build();
    }

    private Response buildError(int status, String error, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status",  status);
        body.put("error",   error);
        body.put("message", message);
        return Response.status(status).entity(body).build();
    }
}