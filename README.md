# Smart Campus API

**Client Server Architectures — Coursework**  
**Student:** Nadeesha Damseth Senanayake | **UOW ID:** w2153394 | **IIT ID:** 20232949

## Tech Stack

| JAX-RS Implementation | Jersey 2.41 |
| HTTP Server | Grizzly 2 (embedded) |
| JSON | Jackson (via Jersey media) |
| Build | Maven 3 |
| Java | 11 |
| Storage | `ConcurrentHashMap` + `CopyOnWriteArrayList` (in-memory) |

## Project Structure

smart-campus-api/
└── src/main/java/com/smartcampus/
    ├── Main.java
    ├── SmartCampusApplication.java        @ApplicationPath("/api/v1")
    ├── model/
    │   ├── Room.java
    │   ├── Sensor.java
    │   └── SensorReading.java
    ├── data/
    │   └── DataStore.java                 Static ConcurrentHashMap store
    ├── resource/
    │   ├── DiscoveryResource.java         GET /api/v1/
    │   ├── RoomResource.java              GET POST DELETE /rooms
    │   ├── SensorResource.java            GET POST /sensors + locator
    │   └── SensorReadingResource.java     GET POST /sensors/{id}/readings
    ├── exception/
    │   ├── RoomNotEmptyException.java
    │   ├── LinkedResourceNotFoundException.java
    │   └── SensorUnavailableException.java
    ├── mapper/
    │   ├── RoomNotEmptyExceptionMapper.java           → 409
    │   ├── LinkedResourceNotFoundExceptionMapper.java → 422
    │   ├── SensorUnavailableExceptionMapper.java      → 403
    │   └── GlobalExceptionMapper.java                 → 500
    └── filter/
        └── LoggingFilter.java


## API Endpoints

| Method | Path | Description | Status |
| `GET` | `/api/v1/` | Discovery — metadata + resource map | 200 |
| `GET` | `/api/v1/rooms` | List all rooms | 200 |
| `POST` | `/api/v1/rooms` | Register a room | 201 |
| `GET` | `/api/v1/rooms/{roomId}` | Get room detail | 200 / 404 |
| `DELETE` | `/api/v1/rooms/{roomId}` | Delete room | 200 / 404 / 409 |
| `POST` | `/api/v1/sensors` | Register a sensor | 201 / 422 |
| `GET` | `/api/v1/sensors[?type=...]` | List / filter sensors | 200 |
| `GET` | `/api/v1/sensors/{id}/readings` | Reading history | 200 |
| `POST` | `/api/v1/sensors/{id}/readings` | Record reading | 201 / 403 |

### Error Response Format

```json
{
    "status": 409,
    "error": "Conflict",
    "message": "Room still has sensors deployed."
}
```

---

## How to Run (NetBeans)

1. **File → New Project → Maven → Java Application**
   - Group Id: `com.smartcampus` · Artifact Id: `smart-campus-api`
2. Replace the generated `pom.xml` with the one in this repo
3. Delete the auto-generated `App.java`
4. Create packages: `.model` `.data` `.resource` `.exception` `.mapper` `.filter`
5. Add all Java files into their respective packages
6. **Right-click project → Properties → Run → Main Class:** `com.smartcampus.Main`
7. **Shift+F11** to build · **F6** to run

Server starts at: `http://localhost:8080/api/v1/`

---

## Quick Test (Postman)

```
1. GET  http://localhost:8080/api/v1/
2. POST http://localhost:8080/api/v1/rooms
   Body: { "id": "LIB-301", "name": "Library", "capacity": 50 }
3. POST http://localhost:8080/api/v1/sensors
   Body: { "id": "TEMP-001", "type": "Temperature", "status": "ACTIVE", "currentValue": 0.0, "roomId": "LIB-301" }
4. POST http://localhost:8080/api/v1/sensors/TEMP-001/readings
   Body: { "value": 22.5 }
5. GET  http://localhost:8080/api/v1/sensors/TEMP-001/readings
6. DELETE http://localhost:8080/api/v1/rooms/LIB-301   → 409 (sensor still inside)
```

All POST requests: set **Body → raw → JSON** and `Content-Type: application/json` in Postman.


# Conceptual Report — Questions & Answers

## Part 1 — Service Architecture & Setup

### Q1.1 — JAX-RS Resource Lifecycle & In-Memory Data Management

JAX-RS resource classes are request-scoped by default — a new instance is created for every incoming HTTP request. This means instance variables are never shared across requests, which sounds safe, but it creates a real problem for in-memory state: any data stored as an instance field would simply disappear at the end of the request. To keep data alive across the life of the server, shared state must live outside the resource class entirely.

In this implementation, all data lives in a static `DataStore` class backed by `ConcurrentHashMap` and `CopyOnWriteArrayList`. Because multiple request threads can hit the store simultaneously, plain `HashMap` would be unsafe — it can corrupt during concurrent rehashing. `ConcurrentHashMap` uses segment-level locking to allow safe concurrent reads and writes without requiring explicit `synchronized` blocks.

```java
// DataStore — shared across all request instances
public final class DataStore {
    private static final Map<String, Room>   rooms   = new ConcurrentHashMap<>();
    private static final Map<String, Sensor> sensors = new ConcurrentHashMap<>();
    private static final Map<String, List<SensorReading>> readings = new ConcurrentHashMap<>();
}

### Q1.2 — HATEOAS & Hypermedia

HATEOAS (Hypermedia As The Engine Of Application State) is Level 3 of the Richardson Maturity Model. The idea is that every response includes links telling the client what it can do next, so the client never needs to hardcode URLs or consult a separate document to navigate the API.

The practical benefit is reduced coupling. If a server changes an endpoint path, clients that follow links are unaffected because they always receive fresh, correct URLs in each response. Static documentation, by contrast, goes stale the moment anything changes and puts the burden of staying in sync on the client developer. A developer exploring the API for the first time can start at the discovery endpoint and navigate the entire surface without reading anything outside the API itself.

```java
@GET @Path("/")
public Response discover() {
    Map<String, Object> resp = new LinkedHashMap<>();
    resp.put("version", "1.0.0");
    resp.put("contact", "campus-systems@university.ac.uk");
    Map<String, String> links = new LinkedHashMap<>();
    links.put("rooms",   "/api/v1/rooms");
    links.put("sensors", "/api/v1/sensors");
    resp.put("resources", links);
    return Response.ok(resp).build();
}
```

---

## Part 2 — Room Management

### Q2.1 — IDs vs Full Objects in Collection Responses

Returning only IDs keeps the payload small and reduces bandwidth, but it forces the client to make a separate `GET /{id}` call for every room it wants to display. In a campus with hundreds of rooms this is the classic N+1 problem — one request to get the ID list, then N more to fetch details. Total latency and server load both increase significantly.

Returning full objects in a single response trades a larger payload for a single round trip. For most use cases — such as a dashboard listing all rooms and their capacities — the bandwidth cost of the extra JSON fields is negligible compared to the cost of hundreds of extra HTTP connections. Full objects is almost always the better default for collection endpoints.

```java
@GET
public Response getAllRooms() {
    return Response.ok(new ArrayList<>(DataStore.getRooms().values())).build();
}
```

---

### Q2.2 — DELETE Idempotency

Yes, DELETE is idempotent in this implementation, consistent with the HTTP specification.

The first `DELETE /rooms/{id}` finds the room, confirms it has no sensors, removes it, and returns `200 OK`. If the same request is sent again, the room no longer exists — the handler returns `404 Not Found`. The response codes differ between calls, but the server state is identical after each: the room is absent in both cases. Idempotency is about the effect on server state, not the uniformity of the response. A repeated DELETE never causes double-deletion or data corruption — there is simply nothing left to delete.

```java
@DELETE @Path("/{roomId}")
public Response deleteRoom(@PathParam("roomId") String roomId) {
    Room room = DataStore.getRoom(roomId);
    if (room == null) {
        return buildError(404, "Not Found", "Room not found.");  // 2nd+ call — safe 404
    }
    if (!room.getSensorIds().isEmpty()) {
        throw new RoomNotEmptyException("Room still has sensors.");
    }
    DataStore.removeRoom(roomId);
    return Response.ok(Map.of("status", "decommissioned")).build();
}
```

---

## Part 3 — Sensor Operations & Linking

### Q3.1 — @Consumes and Media Type Mismatch

The `@Consumes` annotation declares a contract: this endpoint only accepts requests whose `Content-Type` header is `application/json`. If a client sends `text/plain` or `application/xml`, the JAX-RS runtime performs content negotiation before the resource method is even invoked. Finding no message body reader capable of deserialising that content type, the runtime immediately rejects the request with **415 Unsupported Media Type**. The method body never runs, so no partial processing or data corruption can occur. This is a declarative safeguard at the framework level — the developer does not need to check the content type manually inside the method.

```java
@POST
@Consumes(MediaType.APPLICATION_JSON)  // Rejects anything that isn't JSON
public Response registerSensor(Sensor sensor) {
    // Only reached when Content-Type: application/json is present
}
```

---

### Q3.2 — @QueryParam vs Path Parameter for Filtering

REST paths are meant to identify resources, not describe filters. A path like `/sensors/type/CO2` implies that `CO2` is a named sub-resource of a resource called `type`, which is misleading — there is no such resource hierarchy. The sensors collection is a single resource; the type value is just a criterion applied to it.

Query parameters are inherently optional, so one method with `@QueryParam` handles both `GET /sensors` (all) and `GET /sensors?type=CO2` (filtered) with a simple null check — no duplicate route needed. They also compose naturally: `?type=CO2&status=ACTIVE` is trivial to add without touching the URL structure. Path-based filtering would require a new `@Path` mapping for every combination.

```java
@GET
public Response getSensors(@QueryParam("type") String type) {
    List<Sensor> result = new ArrayList<>(DataStore.getSensors().values());
    if (type != null && !type.isBlank()) {
        result = result.stream()
            .filter(s -> type.equalsIgnoreCase(s.getType()))
            .collect(Collectors.toList());
    }
    return Response.ok(result).build();
}
```

---

## Part 4 — Deep Nesting with Sub-Resources

### Q4.1 — Sub-Resource Locator Pattern

The sub-resource locator is a method with `@Path` but no HTTP method annotation. When the runtime matches the path prefix, it calls the method, which returns an instance of a dedicated class to handle the rest of the path. This keeps each class focused on one thing.

A single controller listing every endpoint becomes very hard to navigate as the API grows. Splitting by responsibility means `SensorResource` handles sensor-level operations and hands off anything under `{sensorId}/readings` to `SensorReadingResource`. The locator also validates the sensor ID before constructing the sub-resource, so `SensorReadingResource` always starts in a known-good context and never needs to repeat that check. Each class can also be unit-tested in isolation by constructing it directly — no HTTP server required.

```java
// Sub-resource locator in SensorResource
@Path("{sensorId}/readings")   // No @GET / @POST — this is the locator
public SensorReadingResource getReadingResource(@PathParam("sensorId") String sensorId) {
    if (DataStore.getSensor(sensorId) == null) {
        throw new NotFoundException("Sensor not found: " + sensorId);
    }
    return new SensorReadingResource(sensorId);
}
```

---

## Part 5 — Error Handling, Exception Mapping & Logging

### Q5.2 — HTTP 422 vs HTTP 404

HTTP 404 means the server could not find the resource at the requested URI. When a client posts to `/api/v1/sensors`, that URI is perfectly valid — the endpoint exists. Returning 404 implies the URL is wrong, which it is not.

HTTP 422 Unprocessable Entity means the request was well-formed (correct `Content-Type`, valid JSON syntax) but the instructions inside it could not be carried out. The JSON is structurally correct, but the `roomId` field references a room that does not exist. The problem is a semantic constraint violation within the payload, not a routing error. A client reading a 422 immediately understands that the URL is fine, the format is fine, but a specific field value needs to be corrected — which leads to much faster debugging.

```java
@Provider
public class LinkedResourceNotFoundExceptionMapper
        implements ExceptionMapper<LinkedResourceNotFoundException> {
    @Override
    public Response toResponse(LinkedResourceNotFoundException ex) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status",  422);
        body.put("error",   "Unprocessable Entity");
        body.put("message", ex.getMessage());
        return Response.status(422).entity(body).type(MediaType.APPLICATION_JSON).build();
    }
}
```

---

### Q5.4 — Cybersecurity Risks of Exposing Stack Traces

A raw stack trace hands an attacker a detailed map of the server's internals:

- **Technology fingerprinting** — class names like `org.glassfish.jersey.server.ServerRuntime` reveal the exact framework and library versions. An attacker cross-references these against the CVE database to find known unpatched vulnerabilities.
- **Architecture disclosure** — internal package names such as `com.smartcampus.data.DataStore` expose the codebase structure, making it easier to craft targeted injection or parameter manipulation attempts.
- **Business logic leakage** — exception messages often include runtime values such as query strings, file paths, or field names that should never leave the server.

The `GlobalExceptionMapper` addresses this by logging the full trace internally and returning only a generic, opaque 500 response to the client.

```java
@Provider
public class GlobalExceptionMapper implements ExceptionMapper<Throwable> {
    private static final Logger LOG = Logger.getLogger(GlobalExceptionMapper.class.getName());

    @Override
    public Response toResponse(Throwable t) {
        LOG.log(Level.SEVERE, t.getMessage(), t);  // Full trace logged server-side only
        return Response.status(500)
            .entity(Map.of("status", 500, "error", "Internal Server Error",
                           "message", "Unexpected error. Contact support."))
            .type(MediaType.APPLICATION_JSON).build();
    }
}
```

---

### Q5.5 — JAX-RS Filters vs Manual Logging

Placing log statements manually in every method violates DRY and creates a maintenance problem: every new endpoint added in the future must remember to include them, and any format change requires editing every method individually. It is easy to miss an endpoint and end up with inconsistent or absent log coverage.

A JAX-RS filter registers once and is invoked by the runtime on every request and response automatically — no resource method is aware of it. This guarantees complete, uniform coverage regardless of how many endpoints are added later. It also keeps resource methods clean and focused purely on business logic. Changing the log format, adding correlation IDs, or switching to a structured logger only requires modifying one class.

```java
@Provider
public class LoggingFilter implements ContainerRequestFilter, ContainerResponseFilter {
    private static final Logger LOG = Logger.getLogger(LoggingFilter.class.getName());

    @Override
    public void filter(ContainerRequestContext req) {
        LOG.info("[REQUEST]  " + req.getMethod() + "  " + req.getUriInfo().getAbsolutePath());
    }

    @Override
    public void filter(ContainerRequestContext req, ContainerResponseContext res) {
        LOG.info("[RESPONSE] HTTP " + res.getStatus());
    }
}
```
