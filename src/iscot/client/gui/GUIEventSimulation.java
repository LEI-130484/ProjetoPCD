package iscot.client.gui;

import iscot.enums.Areas;
import iscot.client.AC;
import iscot.client.GroundMoistureSensor;
import iscot.client.HumiditySensor;
import iscot.client.LightSensor;
import iscot.client.Light;
import iscot.client.Irrigation;
import iscot.client.TemperaturaSensor;
import iscot.client.Ventilator;
import iscot.enums.AirConditioningMode;
import iscot.events.SensorEvents.TemperatureSensorEvent;
import iscot.events.SensorEvents.HumiditySensorEvent;
import iscot.events.HighLevelOrderEvents.AreaIrrigationOrderEvent;
import iscot.events.HighLevelOrderEvents.AreaLightingOrderEvent;
import iscot.events.HighLevelOrderEvents.AreaTemperatureOrderEvent;
import iscot.events.HighLevelOrderEvents.AreaVentilationOrderEvent;
import iscot.events.SensorEvents.GroundMoistureSensorEvent;
import iscot.events.SensorEvents.LightSensorEvent;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;

public class GUIEventSimulation extends JFrame {
    private final Areas AREA = Areas.WC;

    private final LightIcon luzIcon;
    private final ACIcon acIcon;
    private final VentilatorIcon ventiladorIcon;
    private final IrrigationIcon regaIcon;

    public GUIEventSimulation() throws ClassNotFoundException, IOException {
        setTitle("IscoT - Simulação GUI Alargada (Fases 1 a 3)");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new GridLayout(2, 4, 15, 15));

        // ==========================================
        // 1. SENSORES (Painéis de Controlo)
        // ==========================================
        TemperaturaSensor temperaturaSensor = new TemperaturaSensor(AREA);
        temperaturaSensor.connectToServer();
        temperaturaSensor.registerWithServer();

        GroundMoistureSensor groundMoistureSensor = new GroundMoistureSensor(AREA);
        groundMoistureSensor.connectToServer();
        groundMoistureSensor.registerWithServer();

        LightSensor lightSensor = new LightSensor(AREA);
        lightSensor.connectToServer();
        lightSensor.registerWithServer();

        HumiditySensor humiditySensor = new HumiditySensor(AREA);
        humiditySensor.connectToServer();
        humiditySensor.registerWithServer();

        // Sensor de Temperatura
        SensorControl sensorTemp = new SensorControl(
                " ", "Sensor Temperatura", "ºC",
                16.0, 30.0, 0.5, 23.0,
                valor -> {
                    try {
                        temperaturaSensor.sendEvent(new TemperatureSensorEvent(AREA, 1, valor));
                    } catch (ClassNotFoundException | IOException e) {
                        e.printStackTrace();
                    }
                }
        );

        // Sensor de Humidade do Ar
        SensorControl sensorHumidadeAr = new SensorControl(
                " ", "Sensor Humidade Ar", "%",
                0.0, 100.0, 1.0, 50.0,
                valor -> {
                    try {
                        humiditySensor.sendEvent(new HumiditySensorEvent(AREA, 1, valor));
                    } catch (ClassNotFoundException | IOException e) {
                        e.printStackTrace();
                    }
                }
        );

        // Sensor de Humidade do Solo
        SensorControl sensorSolo = new SensorControl(
                " ", "Sensor Humidade Solo", "%",
                0.0, 100.0, 1.0, 30.0,
                valor -> {
                    try {
                        groundMoistureSensor.sendEvent(new GroundMoistureSensorEvent(AREA, 1, valor));
                    } catch (ClassNotFoundException | IOException e) {
                        e.printStackTrace();
                    }
                }
        );

        // Sensor de Luz
        SensorControl sensorLuz = new SensorControl(
                " ", "Sensor de Luz", "lx",
                0.0, 1000.0, 10.0, 200.0,
                valor -> {
                    try {
                        lightSensor.sendEvent(new LightSensorEvent(AREA, 1, valor));
                    } catch (ClassNotFoundException | IOException e) {
                        e.printStackTrace();
                    }
                }
        );

        // ==========================================
        // 2. ATUADORES (Componentes Visuais + Botões de Simulação)
        // ==========================================
        Light luz = new Light(AREA);
        luz.connectToServer();
        luz.registerWithServer();

        Irrigation rega = new Irrigation(AREA);
        rega.connectToServer();
        rega.registerWithServer();

        AC ac = new AC(AREA);
        ac.connectToServer();
        ac.registerWithServer();

        Ventilator ventilator = new Ventilator(AREA);
        ventilator.connectToServer();
        ventilator.registerWithServer();

        
        
        // A) Atuador de Iluminação (LightIcon)
        luzIcon = new LightIcon();
        luzIcon.setLigada(false);
        JPanel painelLuz = criarPainelAtuador("Luz", luzIcon);
    
        // B) Atuador de Ar Condicionado (ACIcon)
        acIcon = new ACIcon();
        acIcon.setModo(AirConditioningMode.Desligado);
        JPanel painelAC = criarPainelAtuador("AC", acIcon);
    
        // C) Atuador de Ventilação (VentilatorIcon)
        ventiladorIcon = new VentilatorIcon();
        ventiladorIcon.setLigado(false);
        JPanel painelVentilador = criarPainelAtuador("Ventilador", ventiladorIcon);
    
        // D) Atuador de Rega (IrrigationIcon)
        regaIcon = new IrrigationIcon();
        regaIcon.setAtiva(false);
        JPanel painelRega = criarPainelAtuador("Rega", regaIcon);

        Thread threadVentilador = new Thread(() -> {
            try {
                AreaVentilationOrderEvent event = (AreaVentilationOrderEvent) ventilator.listenToServer();
			    ventiladorIcon.setLigado(event.getStartVentilation() == AirConditioningMode.Ventilação ? true : false);
            } catch (ClassNotFoundException | IOException e) {
                e.printStackTrace();
            }
        }, "Ventilador");
        threadVentilador.start();

        Thread threadAC = new Thread(() -> {
            try {
                AreaTemperatureOrderEvent event = (AreaTemperatureOrderEvent) ac.listenToServer();
			    acIcon.setModo(event.getOrder());
            } catch (ClassNotFoundException | IOException e) {
                e.printStackTrace();
            }
        }, "AC");
        threadAC.start();

        Thread threadRega = new Thread(() -> {
            try {
                AreaIrrigationOrderEvent event = (AreaIrrigationOrderEvent) rega.listenToServer();
                //System.out.println(event.startIrrigation());
                regaIcon.setAtivo(event.startIrrigation());
            } catch (ClassNotFoundException | IOException e) {
                e.printStackTrace();
            }
        }, "Rega");
        threadRega.start();

        Thread threadLuz = new Thread(() -> {
            try {
                AreaLightingOrderEvent event = (AreaLightingOrderEvent) luz.listenToServer();
                luzIcon.setAtivo(event.turnOn());
            } catch (ClassNotFoundException | IOException e) {
                e.printStackTrace();
            }
        }, "Luz");
        threadLuz.start();
    
        // Adicionar todos os painéis à janela principal
        add(sensorTemp);
        add(sensorHumidadeAr);
        add(sensorSolo);
        add(sensorLuz);
    
        add(painelAC);
        add(painelVentilador);
        add(painelRega);
        add(painelLuz);

        pack();
        setLocationRelativeTo(null);

    }

    private JPanel criarPainelAtuador(String titulo, JComponent icone) {
        JPanel painel = new JPanel(new BorderLayout(5, 5));
        painel.setBorder(BorderFactory.createTitledBorder(titulo));
        painel.add(icone, BorderLayout.CENTER);
        return painel;
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                new GUIEventSimulation().setVisible(true);
            } catch (ClassNotFoundException | IOException e) {
                e.printStackTrace();
            }
        });
    }
}