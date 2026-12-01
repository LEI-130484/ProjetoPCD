package iscot.client;

import java.io.IOException;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;

import iscot.enums.Areas;
import iscot.enums.Type;
import iscot.events.Event;
import iscot.events.HighLevelOrderEvents.AreaIrrigationOrderEvent;
import iscot.events.HighLevelOrderEvents.AreaLightingOrderEvent;
import iscot.events.HighLevelOrderEvents.AreaTemperatureOrderEvent;
import iscot.events.HighLevelOrderEvents.AreaVentilationOrderEvent;
import iscot.events.ReceptionConfirmationMessage;
import iscot.events.SensorEvents.GroundMoistureSensorEvent;
import iscot.events.SensorEvents.HumiditySensorEvent;
import iscot.events.SensorEvents.LightSensorEvent;
import iscot.events.SensorEvents.TemperatureSensorEvent;
import iscot.server.Server;

public class Decisor extends Client {

    private static final double HUMIDITY_THRESHOLD = 70.0;
    private static final double LOW_LIGHT_THRESHOLD = 200.0;
    private static final double HIGH_TEMP_THRESHOLD = 26.0;
    private static final double LOW_TEMP_THRESHOLD = 18.0;

    private final Map<Areas, Boolean> acHeatingOrCoolingByArea = new EnumMap<>(Areas.class);

    public Decisor(Areas area) {
        this(Type.DECIDER, area);
    }

    public Decisor(Type type, Areas area) {
        super(type, area);
    }

    @Override
    protected void onEventReceived(Event event) {
        try {
            if (event instanceof HumiditySensorEvent humidityEvent) {
                handleHumidity(humidityEvent);
            } else if (event instanceof TemperatureSensorEvent tempEvent) {
                handleTemperature(tempEvent);
            } else if (event instanceof LightSensorEvent lightEvent) {
                handleLight(lightEvent);
            } else if (event instanceof GroundMoistureSensorEvent moistureEvent) {
                handleGroundMoisture(moistureEvent);
            }
            sendReceptionConfirmation(event, ReceptionConfirmationMessage.Status.OK);
        } catch (RuntimeException ex) {
            sendReceptionConfirmation(event, ReceptionConfirmationMessage.Status.NOK);
            throw ex;
        } finally {
            sendConsumptionAck();
        }
    }

    private void handleHumidity(HumiditySensorEvent event) {
        Areas targetArea = resolveArea(event.getArea());
        boolean highHumidity = event.getHumidityPercentage() > HUMIDITY_THRESHOLD;
        boolean acBusyHeatingOrCooling = isAcHeatingOrCooling(targetArea);

        boolean shouldStartVentilation = highHumidity && !acBusyHeatingOrCooling;

        if (highHumidity && acBusyHeatingOrCooling) {
            System.out.println("[DECISOR " + getDeviceId() + " | " + targetArea
                    + "] Humidade elevada (" + event.getHumidityPercentage()
                    + "%), mas AC em Aquecimento/Frio: ventilação não ativada.");
        }

        AreaVentilationOrderEvent order = new AreaVentilationOrderEvent(
                targetArea,
                getDeviceId(),
                shouldStartVentilation
        );
        sendOrder(order, "AreaVentilationOrderEvent");
    }

    private void handleTemperature(TemperatureSensorEvent event) {
        Areas targetArea = resolveArea(event.getArea());
        double temp = event.getTemperature();

        boolean heatingOrCooling = temp > 24.0 || temp < 21.0 || temp > HIGH_TEMP_THRESHOLD || temp < LOW_TEMP_THRESHOLD;
        setAcHeatingOrCooling(targetArea, heatingOrCooling);

        AreaTemperatureOrderEvent order = new AreaTemperatureOrderEvent(
                targetArea,
                getDeviceId(),
                temp
        );
        sendOrder(order, "AreaTemperatureOrderEvent");
    }

    private void handleLight(LightSensorEvent event) {
        Areas targetArea = resolveArea(event.getArea());
        double lightValue = event.getLuz();
        boolean turnOnLight = lightValue < LOW_LIGHT_THRESHOLD;

        AreaLightingOrderEvent order = new AreaLightingOrderEvent(
                targetArea,
                getDeviceId(),
                turnOnLight
        );
        sendOrder(order, "AreaLightingOrderEvent");
    }

    private void handleGroundMoisture(GroundMoistureSensorEvent event) {
        Areas targetArea = resolveArea(event.getArea());
        boolean startIrrigation = event.isDry();

        AreaIrrigationOrderEvent order = new AreaIrrigationOrderEvent(
                targetArea,
                getDeviceId(),
                startIrrigation
        );
        sendOrder(order, "AreaIrrigationOrderEvent");
    }

    private synchronized void setAcHeatingOrCooling(Areas area, boolean active) {
        acHeatingOrCoolingByArea.put(area, active);
    }

    private synchronized boolean isAcHeatingOrCooling(Areas area) {
        return Boolean.TRUE.equals(acHeatingOrCoolingByArea.get(area));
    }

    private Areas resolveArea(Areas eventArea) {
        return eventArea != null ? eventArea : getArea();
    }

    private void sendOrder(Event order, String orderName) {
        try {
            sendEvent(order);
            System.out.println("[DECISOR " + getDeviceId() + " | " + getArea() + "] Enviou " + orderName + ": " + order);
        } catch (IOException e) {
            System.err.println("[DECISOR " + getDeviceId() + "] Erro ao enviar " + orderName + ": " + e.getMessage());
        }
    }

    private static Areas parseArea(String raw) {
        for (Areas a : Areas.values()) {
            if (a.name().equalsIgnoreCase(raw)) {
                return a;
            }
        }
        throw new IllegalArgumentException("Área inválida '" + raw + "'. Válidas: " + Arrays.toString(Areas.values()));
    }

    private static Type parseType(String raw) {
        for (Type t : Type.values()) {
            if (t.name().equalsIgnoreCase(raw)) {
                return t;
            }
        }
        throw new IllegalArgumentException("Tipo de dispositivo inválido '" + raw + "'. Válidos: " + Arrays.toString(Type.values()));
    }

    public static void main(String[] args) throws Exception {
        String host = null;
        int port = Server.PORTO;
        Areas area = Areas.WC;
        Type type = Type.DECIDER;

        try {
            if (args.length >= 1 && !args[0].isBlank()) {
                host = args[0].trim();
            }
            if (args.length >= 2 && !args[1].isBlank()) {
                port = Integer.parseInt(args[1].trim());
                if (port < 1 || port > 65535) {
                    throw new IllegalArgumentException("Porto fora do intervalo válido (1-65535): " + port);
                }
            }
            if (args.length >= 3 && !args[2].isBlank()) {
                area = parseArea(args[2].trim());
            }
            if (args.length >= 4 && !args[3].isBlank()) {
                type = parseType(args[3].trim());
            }
        } catch (IllegalArgumentException ex) {
            System.err.println("[ARGS] " + ex.getMessage());
            System.err.println("Uso: java iscot.client.Decisor [IP] [PORT] [Area] [Type]");
            System.exit(1);
            return;
        }

        Decisor decisor = new Decisor(type, area);
        decisor.connectToServer(host, port);
        if (!decisor.registerWithServer()) {
            System.err.println("[DECISOR] Registo recusado pelo servidor.");
            return;
        }
        decisor.startListening();
    }
}