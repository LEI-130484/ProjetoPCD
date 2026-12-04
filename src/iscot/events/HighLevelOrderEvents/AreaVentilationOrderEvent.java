package iscot.events.HighLevelOrderEvents;

import iscot.enums.AirConditioningMode;
import iscot.enums.Areas;
import iscot.events.HighLevelOrderEvent;

public class AreaVentilationOrderEvent extends HighLevelOrderEvent {
    private AirConditioningMode conditioningMode;

    public AreaVentilationOrderEvent(Areas area, int id, AirConditioningMode mode) {
        super(area, id);
        this.conditioningMode = mode;
    }

    public AirConditioningMode getStartVentilation() {
        return this.conditioningMode;
    }

    @Override
    public String toString() {
        return "AreaVentilationOrderEvent [Area=" + getArea() + ", Ventilação=" + getStartVentilation() + "]";
    }
}