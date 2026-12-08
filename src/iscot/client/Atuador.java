package iscot.client;

import java.io.IOException;

import iscot.enums.Areas;
import iscot.enums.Type;
import iscot.events.HighLevelOrderEvent;
import iscot.events.HighLevelOrderEvents.AreaIrrigationOrderEvent;
import iscot.events.HighLevelOrderEvents.AreaLightingOrderEvent;
import iscot.events.HighLevelOrderEvents.AreaTemperatureOrderEvent;
import iscot.events.HighLevelOrderEvents.AreaVentilationOrderEvent;

public abstract class Atuador extends Client{

    public Atuador(Areas area) {
        super(Type.ACTUATOR, area);
    }

    public HighLevelOrderEvent getEventFromServer() throws ClassNotFoundException, IOException {
        HighLevelOrderEvent event = (HighLevelOrderEvent) getInClient().readObject();

        return event;
    }

    public boolean isSuitable(HighLevelOrderEvent event) {
        if(this instanceof Light) {
            return event instanceof AreaLightingOrderEvent;
        }

        if(this instanceof AC) {
            return event instanceof AreaTemperatureOrderEvent;
        }

        if(this instanceof Irrigation) {
            return event instanceof AreaIrrigationOrderEvent;
        }

        if(this instanceof Ventilator) {
            return event instanceof AreaVentilationOrderEvent;
        }

        return false;
    }


    public HighLevelOrderEvent listenToServer() throws ClassNotFoundException, IOException {
        while(true) {
            HighLevelOrderEvent event = (HighLevelOrderEvent) getEventFromServer();
            if(isSuitable(event)) {
                System.out.println(event);
                return event;
            }
	    }
    }

}
