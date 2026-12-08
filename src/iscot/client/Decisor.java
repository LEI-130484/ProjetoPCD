package iscot.client;

import java.io.IOException;

import iscot.enums.AirConditioningMode;
import iscot.enums.Areas;
import iscot.enums.Type;
import iscot.events.SensorEvent;
import iscot.events.HighLevelOrderEvents.AreaIrrigationOrderEvent;
import iscot.events.HighLevelOrderEvents.AreaLightingOrderEvent;
import iscot.events.HighLevelOrderEvents.AreaTemperatureOrderEvent;
import iscot.events.HighLevelOrderEvents.AreaVentilationOrderEvent;
import iscot.events.SensorEvents.GroundMoistureSensorEvent;
import iscot.events.SensorEvents.HumiditySensorEvent;
import iscot.events.SensorEvents.LightSensorEvent;
import iscot.events.SensorEvents.TemperatureSensorEvent;

public class Decisor extends Client{
    private static final double HIGH_HUMIDITY_THRESHOLD = 70.0;
    private static final double LOW_HUMIDITY_THRESHOLD = 20.0;
    private static final double LOW_LIGHT_THRESHOLD = 200.0;
    private static final double MOISTURE_THRESHOLD = 30.0;
    private static final double HIGH_TEMP_THRESHOLD = 26.0;
    private static final double LOW_TEMP_THRESHOLD = 18.0;

    public Decisor() {
        super(Type.DECIDER, Areas.WC);
    }

    public Decisor(Areas area) {
        super(Type.DECIDER, area);
    }

    public void listens() throws ClassNotFoundException, IOException {
        connectToServer();
        registerWithServer();

        while(true) {
            SensorEvent event = (SensorEvent) getInClient().readObject();
            System.out.println(event);

            if(event instanceof GroundMoistureSensorEvent groundMoistureSensorEvent) {
                handleMoisture(groundMoistureSensorEvent);
            }
            if(event instanceof HumiditySensorEvent humiditySensorEvent) {
                handleHumidity(humiditySensorEvent);
            }
            if(event instanceof LightSensorEvent lightSensorEvent) {
                handleLight(lightSensorEvent);
            }
            if(event instanceof TemperatureSensorEvent temperatureSensorEvent) {
                handleTemperature(temperatureSensorEvent);
            }
        }
    }

    private void handleLight(LightSensorEvent event) throws ClassNotFoundException, IOException {
        if(event.getLuz() < LOW_LIGHT_THRESHOLD) {
            sendEvent(new AreaLightingOrderEvent(getArea(), 0, true));
        } 
        else {
            sendEvent(new AreaLightingOrderEvent(getArea(), 0, false));
        }
    }

    private void handleHumidity(HumiditySensorEvent event) throws ClassNotFoundException, IOException {
        if(event.getHumidityPercentage() > HIGH_HUMIDITY_THRESHOLD) {
            sendEvent(new AreaVentilationOrderEvent(getArea(), 0, AirConditioningMode.Ventilação));
        } 
        else if(event.getHumidityPercentage() < LOW_HUMIDITY_THRESHOLD) {
            sendEvent(new AreaVentilationOrderEvent(getArea(), 0, AirConditioningMode.Desligado));
        } 
    }

    private void handleMoisture(GroundMoistureSensorEvent event) throws ClassNotFoundException, IOException {
        if(event.getMoisture() < MOISTURE_THRESHOLD) {
            sendEvent(new AreaIrrigationOrderEvent(getArea(), 0, true));
        } 
        else {
            sendEvent(new AreaIrrigationOrderEvent(getArea(), 0, false));
        }
    }

    private void handleTemperature(TemperatureSensorEvent event) throws ClassNotFoundException, IOException {
        if(event.getTemperature() < LOW_TEMP_THRESHOLD) {
            sendEvent(new AreaTemperatureOrderEvent(getArea(), 0, AirConditioningMode.Aquecimento));
        } 
        else if(event.getTemperature() > HIGH_TEMP_THRESHOLD) {
            sendEvent(new AreaTemperatureOrderEvent(getArea(), 0, AirConditioningMode.Frio));
        }
    }    

    public void main(String[] args) throws ClassNotFoundException, IOException {
        if(args.length != 1) {
            System.out.println("erro nos argumentos");
            return;
        }

        Decisor decisor = new Decisor(Areas.valueOf(args[0]));
        decisor.listens();
    }
}
