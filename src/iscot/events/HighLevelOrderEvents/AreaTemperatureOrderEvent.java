package iscot.events.HighLevelOrderEvents;

import iscot.enums.Areas;
import iscot.events.HighLevelOrderEvent;

public class AreaTemperatureOrderEvent extends HighLevelOrderEvent {
    private boolean heating;
    private boolean cooling;

    public AreaTemperatureOrderEvent(Areas area, int id, boolean heating, boolean cooling) {
        super(area, id);

        this.cooling = cooling;
        this.heating = heating;
    }

    //-1 arrefecer
    // 1 aquecer
    public int getOrder() {
        if(this.cooling) {
            return -1;
        }
        return 1;
    }

    @Override
    public String toString() {
        return "AreaTemperatureOrderEvent [Area=" + getArea() + ", Ordem=" + getOrder() + "ºC]";
    }
}