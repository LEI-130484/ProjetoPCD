package iscot.events.HighLevelOrderEvents;

import iscot.enums.AirConditioningMode;
import iscot.enums.Areas;
import iscot.events.HighLevelOrderEvent;

public class AreaTemperatureOrderEvent extends HighLevelOrderEvent {
    private AirConditioningMode conditioningMode;

    public AreaTemperatureOrderEvent(Areas area, int id, AirConditioningMode mode) {
        super(area, id);

        this.conditioningMode = mode;
    }

    public AirConditioningMode getOrder() {
        return this.conditioningMode;
    }

    @Override
    public String toString() {
        return "AreaTemperatureOrderEvent [Area=" + getArea() + ", Ordem=" + getOrder() + "ºC]";
    }
}