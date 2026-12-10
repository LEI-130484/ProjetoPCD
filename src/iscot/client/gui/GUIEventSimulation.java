package iscot.client.gui;

import iscot.client.AC;
import iscot.client.GroundMoistureSensor;
import iscot.client.HumiditySensor;
import iscot.client.Irrigation;
import iscot.client.Light;
import iscot.client.LightSensor;
import iscot.client.TemperaturaSensor;
import iscot.client.Ventilator;
import iscot.enums.AirConditioningMode;
import iscot.enums.Areas;
import iscot.events.HighLevelOrderEvents.AreaIrrigationOrderEvent;
import iscot.events.HighLevelOrderEvents.AreaLightingOrderEvent;
import iscot.events.HighLevelOrderEvents.AreaTemperatureOrderEvent;
import iscot.events.HighLevelOrderEvents.AreaVentilationOrderEvent;
import iscot.events.SensorEvents.GroundMoistureSensorEvent;
import iscot.events.SensorEvents.HumiditySensorEvent;
import iscot.events.SensorEvents.LightSensorEvent;
import iscot.events.SensorEvents.TemperatureSensorEvent;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class GUIEventSimulation extends JFrame {
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private final Areas AREA = Areas.Kitchen;

    private final LightIcon luzIcon;
    private final ACIcon acIcon;
    private final VentilatorIcon ventiladorIcon;
    private final IrrigationIcon regaIcon;
    private final JTextArea logArea;

    private final Object historyLock = new Object();
    private final List<String> actionHistory = new ArrayList<>();

    private final TemperaturaSensor temperaturaSensor;
    private final GroundMoistureSensor groundMoistureSensor;
    private final LightSensor lightSensor;
    private final HumiditySensor humiditySensor;
    private final Light luz;
    private final Irrigation rega;
    private final AC ac;
    private final Ventilator ventilator;

    private volatile boolean running = true;

    public GUIEventSimulation() throws ClassNotFoundException, IOException {
        setTitle("Simulação GUI");
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setLayout(new BorderLayout(10, 10));

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                fecharLigacoes();
                dispose();
            }
        });

        JPanel gridPrincipal = new JPanel(new GridLayout(2, 4, 15, 15));

        // ==========================================
        // 1. SENSORES (Painéis de Controlo)
        // ==========================================
        temperaturaSensor = new TemperaturaSensor(AREA);
        temperaturaSensor.connectToServer();
        temperaturaSensor.registerWithServer();

        groundMoistureSensor = new GroundMoistureSensor(AREA);
        groundMoistureSensor.connectToServer();
        groundMoistureSensor.registerWithServer();

        lightSensor = new LightSensor(AREA);
        lightSensor.connectToServer();
        lightSensor.registerWithServer();

        humiditySensor = new HumiditySensor(AREA);
        humiditySensor.connectToServer();
        humiditySensor.registerWithServer();

        SensorControl sensorTemp = new SensorControl(
                " ", "Sensor Temperatura", "ºC",
                16.0, 30.0, 0.5, 23.0,
                valor -> enviarAssincrono("Sensor Temperatura", valor + " ºC",
                        () -> temperaturaSensor.sendEvent(new TemperatureSensorEvent(AREA, 1, valor)))
        );

        SensorControl sensorHumidadeAr = new SensorControl(
                " ", "Sensor Humidade Ar", "%",
                0.0, 100.0, 1.0, 50.0,
                valor -> enviarAssincrono("Sensor Humidade Ar", valor + " %",
                        () -> humiditySensor.sendEvent(new HumiditySensorEvent(AREA, 1, valor)))
        );

        SensorControl sensorSolo = new SensorControl(
                " ", "Sensor Humidade Solo", "%",
                0.0, 100.0, 1.0, 30.0,
                valor -> enviarAssincrono("Sensor Humidade Solo", valor + " %",
                        () -> groundMoistureSensor.sendEvent(new GroundMoistureSensorEvent(AREA, 1, valor)))
        );

        SensorControl sensorLuz = new SensorControl(
                " ", "Sensor de Luz", "lx",
                0.0, 1000.0, 10.0, 200.0,
                valor -> enviarAssincrono("Sensor de Luz", valor + " lx",
                        () -> lightSensor.sendEvent(new LightSensorEvent(AREA, 1, valor)))
        );

        // ==========================================
        // 2. ATUADORES (Componentes Visuais)
        // ==========================================
        luz = new Light(AREA);
        luz.connectToServer();
        luz.registerWithServer();

        rega = new Irrigation(AREA);
        rega.connectToServer();
        rega.registerWithServer();

        ac = new AC(AREA);
        ac.connectToServer();
        ac.registerWithServer();

        ventilator = new Ventilator(AREA);
        ventilator.connectToServer();
        ventilator.registerWithServer();

        luzIcon = new LightIcon();
        luzIcon.setLigada(false);
        JPanel painelLuz = criarPainelAtuador("Luz", luzIcon);

        acIcon = new ACIcon();
        acIcon.setModo(AirConditioningMode.Desligado);
        JPanel painelAC = criarPainelAtuador("AC", acIcon);

        ventiladorIcon = new VentilatorIcon();
        ventiladorIcon.setLigado(false);
        JPanel painelVentilador = criarPainelAtuador("Ventilador", ventiladorIcon);

        regaIcon = new IrrigationIcon();
        regaIcon.setAtiva(false);
        JPanel painelRega = criarPainelAtuador("Rega", regaIcon);

        new Thread(() -> {
            try {
                while (running) {
                    AreaVentilationOrderEvent event = (AreaVentilationOrderEvent) ventilator.listenToServer();
                    if (event == null) {
                        break;
                    }
                    boolean ligado = event.getStartVentilation() == AirConditioningMode.Ventilação;
                    SwingUtilities.invokeLater(() -> ventiladorIcon.setLigado(ligado));
                    registarAcaoHistorico(ligado ? "Ventilador ligado" : "Ventilador desligado");
                }
            } catch (ClassNotFoundException | IOException e) {
                if (running) {
                    appendLog("Ventilador desligou/erro: " + e.getMessage() + " - " + agora());
                }
            }
        }, "Ventilador").start();

        new Thread(() -> {
            try {
                while (running) {
                    AreaTemperatureOrderEvent event = (AreaTemperatureOrderEvent) ac.listenToServer();
                    if (event == null) {
                        break;
                    }
                    AirConditioningMode modo = event.getOrder();
                    SwingUtilities.invokeLater(() -> acIcon.setModo(modo));
                    registarAcaoHistorico("Ar condicionado em modo " + modo);
                }
            } catch (ClassNotFoundException | IOException e) {
                if (running) {
                    appendLog("AC desligou/erro: " + e.getMessage() + " - " + agora());
                }
            }
        }, "AC").start();

        new Thread(() -> {
            try {
                while (running) {
                    AreaIrrigationOrderEvent event = (AreaIrrigationOrderEvent) rega.listenToServer();
                    if (event == null) {
                        break;
                    }
                    boolean ativa = event.startIrrigation();
                    SwingUtilities.invokeLater(() -> regaIcon.setAtiva(ativa));
                    registarAcaoHistorico(ativa ? "Rega ligada" : "Rega desligada");
                }
            } catch (ClassNotFoundException | IOException e) {
                if (running) {
                    appendLog("Rega desligou/erro: " + e.getMessage() + " - " + agora());
                }
            }
        }, "Rega").start();

        new Thread(() -> {
            try {
                while (running) {
                    AreaLightingOrderEvent event = (AreaLightingOrderEvent) luz.listenToServer();
                    if (event == null) {
                        break;
                    }
                    boolean ligada = event.turnOn();
                    SwingUtilities.invokeLater(() -> luzIcon.setLigada(ligada));
                    registarAcaoHistorico(ligada ? "Lâmpada ligada" : "Lâmpada desligada");
                }
            } catch (ClassNotFoundException | IOException e) {
                if (running) {
                    appendLog("Luz desligou/erro: " + e.getMessage() + " - " + agora());
                }
            }
        }, "Luz").start();

        gridPrincipal.add(sensorTemp);
        gridPrincipal.add(sensorHumidadeAr);
        gridPrincipal.add(sensorSolo);
        gridPrincipal.add(sensorLuz);

        gridPrincipal.add(painelAC);
        gridPrincipal.add(painelVentilador);
        gridPrincipal.add(painelRega);
        gridPrincipal.add(painelLuz);

        // ==========================================
        // 3. LOGS E HISTÓRICO DE AÇÕES NO ECRÃ
        // ==========================================
        logArea = new JTextArea(7, 60);
        logArea.setEditable(false);
        logArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));

        JButton btnVerHistorico = new JButton("Ver Histórico");
        btnVerHistorico.addActionListener(e -> mostrarJanelaHistorico());

        JPanel barraLogs = new JPanel(new BorderLayout());
        barraLogs.add(btnVerHistorico, BorderLayout.EAST);

        JPanel painelInferior = new JPanel(new BorderLayout(5, 5));
        painelInferior.add(barraLogs, BorderLayout.NORTH);
        painelInferior.add(new JScrollPane(logArea), BorderLayout.CENTER);

        add(gridPrincipal, BorderLayout.CENTER);
        add(painelInferior, BorderLayout.SOUTH);

        pack();
        setLocationRelativeTo(null);
    }

    private void registarAcaoHistorico(String descricaoAcao) {
        String entrada = descricaoAcao + " - " + agora();
        synchronized (historyLock) {
            actionHistory.add(entrada);
        }
        appendLog(entrada);
    }

    public List<String> getHistoricoAcoes() {
        synchronized (historyLock) {
            return new ArrayList<>(actionHistory);
        }
    }

    private void mostrarJanelaHistorico() {
        List<String> registos = getHistoricoAcoes();

        JDialog dialog = new JDialog(this, "Histórico de Ações", false);
        dialog.setLayout(new BorderLayout(8, 8));

        JTextArea area = new JTextArea();
        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));

        if (registos.isEmpty()) {
            area.setText("Nenhuma ação tomada desde o arranque.");
        } else {
            StringBuilder sb = new StringBuilder();
            for (String registo : registos) {
                sb.append(registo).append(System.lineSeparator());
            }
            area.setText(sb.toString());
        }

        JButton btnFechar = new JButton("Fechar");
        btnFechar.addActionListener(e -> dialog.dispose());

        JPanel rodape = new JPanel();
        rodape.add(btnFechar);

        dialog.add(new JScrollPane(area), BorderLayout.CENTER);
        dialog.add(rodape, BorderLayout.SOUTH);
        dialog.setSize(420, 240);
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    @FunctionalInterface
    private interface Enviosensor {
        void executar() throws ClassNotFoundException, IOException;
    }

    private void enviarAssincrono(String nomeSensor, String detalhe, Enviosensor acao) {
        new Thread(() -> {
            try {
                acao.executar();
                appendLog(nomeSensor + ": " + detalhe + " - " + agora());
            } catch (ClassNotFoundException | IOException e) {
                appendLog("Erro em " + nomeSensor + ": " + e.getMessage() + " - " + agora());
            }
        }, "Sender-" + nomeSensor).start();
    }

    private void fecharLigacoes() {
        running = false;
        List<AutoCloseable> sockets = List.of(
                temperaturaSensor::closeConnection,
                groundMoistureSensor::closeConnection,
                lightSensor::closeConnection,
                humiditySensor::closeConnection,
                luz::closeConnection,
                rega::closeConnection,
                ac::closeConnection,
                ventilator::closeConnection
        );
        for (AutoCloseable c : sockets) {
            try {
                c.close();
            } catch (Exception ignored) {
            }
        }
    }

    private void appendLog(String msg) {
        SwingUtilities.invokeLater(() -> {
            logArea.append(msg + System.lineSeparator());
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }

    private String agora() {
        return LocalTime.now().format(TIME_FORMAT);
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