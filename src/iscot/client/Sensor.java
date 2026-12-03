package iscot.client;

import iscot.enums.Areas;
import iscot.enums.Type;

public abstract class Sensor extends Client{

    public Sensor(Areas area) {
        super(Type.SENSOR, area);
    }
}
