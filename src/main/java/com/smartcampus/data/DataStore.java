package com.smartcampus.data;

import com.smartcampus.model.Room;
import com.smartcampus.model.Sensor;
import com.smartcampus.model.SensorReading;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public final class DataStore {

    private static final Map<String, Room> rooms = new ConcurrentHashMap<>();
    private static final Map<String, Sensor> sensors = new ConcurrentHashMap<>();
    private static final Map<String, List<SensorReading>> readings = new ConcurrentHashMap<>();

    private DataStore() {
    }

    public static Map<String, Room> getRooms() { return rooms; }
    public static Room getRoom(String id) { return rooms.get(id); }
    public static void putRoom(Room room) { rooms.put(room.getId(), room); }
    public static Room removeRoom(String id) { return rooms.remove(id); }

    public static Map<String, Sensor> getSensors() { return sensors; }
    public static Sensor getSensor(String id) { return sensors.get(id); }
    public static void putSensor(Sensor sensor) { sensors.put(sensor.getId(), sensor); }

    public static List<SensorReading> getReadingsForSensor(String sensorId) {
        return readings.computeIfAbsent(sensorId, k -> new CopyOnWriteArrayList<>());
    }

    public static void addReading(String sensorId, SensorReading reading) {
        getReadingsForSensor(sensorId).add(reading);
    }
}