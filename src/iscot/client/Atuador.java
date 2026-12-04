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
        System.out.println(event);

        return event;
    }

    public boolean isSuitable(Atuador atuador, HighLevelOrderEvent event) {
        if(atuador instanceof Luz && event instanceof AreaLightingOrderEvent) {
            return true;
        }

        if(atuador instanceof AC && event instanceof AreaTemperatureOrderEvent) {
            return true;
        }

        if(atuador instanceof Rega && event instanceof AreaIrrigationOrderEvent) {
            return true;
        }

        if(atuador instanceof Ventilator && event instanceof AreaVentilationOrderEvent) {
            return true;
        }

        return false;
    }


    public HighLevelOrderEvent listenToServer(Atuador atuador) throws ClassNotFoundException, IOException {
        while(true) {
            HighLevelOrderEvent event = (HighLevelOrderEvent) getEventFromServer();
            if(isSuitable(atuador, event)) {
                return event;
            }
	    }
    }

}
