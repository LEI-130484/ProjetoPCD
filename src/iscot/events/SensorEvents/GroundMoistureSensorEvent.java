package iscot.events.SensorEvents;

import iscot.enums.Areas;
import iscot.events.SensorEvent;

public class GroundMoistureSensorEvent extends SensorEvent {
    private double moisture;

    public GroundMoistureSensorEvent(Areas area, int id, double moisture) {
        super(area, id);
        this.moisture = moisture;
    }

    public double getMoisture() {
        return this.moisture;
    }

    @Override
    public String toString() {
        return "GroundMoistureSensorEvent [Area=" + getArea() + ", Terreno Seco=" + moisture + "]";
    }
}