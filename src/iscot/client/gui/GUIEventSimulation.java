package iscot.client.gui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;

import iscot.client.Client;
import iscot.enums.AirConditioningMode;
import iscot.enums.Areas;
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

public class GUIEventSimulation extends JFrame {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final Client guiClient;

    private final LightIcon luzIcon;
    private final ACIcon acIcon;
    private final VentilatorIcon ventiladorIcon;
    private final IrrigationIcon regaIcon;
    private final JTextArea logArea;

    private final Object historyLock = new Object();
    private final List<String> actionHistory = new ArrayList<>();
    private String ultimaDescricaoLocal = null;
    private long ultimaDescricaoLocalMillis = 0L;

    public GUIEventSimulation(Client guiClient) {
        this.guiClient = guiClient;

        setTitle("IscoT - Simulação GUI (ID=" + guiClient.getDeviceId() + " | " + guiClient.getArea() + ")");
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        setLayout(new BorderLayout(10, 10));

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                encerrarSimulacao();
            }
        });

        JPanel gridPrincipal = new JPanel(new GridLayout(2, 4, 15, 15));
        gridPrincipal.setBorder(BorderFactory.createEmptyBorder(10, 10, 0, 10));

        //SENSORES

        SensorControl sensorTemp = new SensorControl(
                " ", "Sensor Temperatura", "ºC",
                16.0, 30.0, 0.5, 23.0,
                valor -> publishEventAsync(new TemperatureSensorEvent(Areas.Kitchen, guiClient.getDeviceId(), valor))
        );

        SensorControl sensorHumidadeAr = new SensorControl(
                " ", "Sensor Humidade Ar", "%",
                0.0, 100.0, 1.0, 50.0,
                valor -> publishEventAsync(new HumiditySensorEvent(Areas.WC, guiClient.getDeviceId(), valor))
        );

        SensorControl sensorSolo = new SensorControl(
                " ", "Sensor Humidade Solo", "%",
                0.0, 100.0, 1.0, 30.0,
                valor -> publishEventAsync(new GroundMoistureSensorEvent(Areas.Garden, guiClient.getDeviceId(), valor < 30.0))
        );

        SensorControl sensorLuz = new SensorControl(
                " ", "Sensor de Luz", "lx",
                0.0, 1000.0, 10.0, 200.0,
                valor -> publishEventAsync(new LightSensorEvent(Areas.LivingRoom, guiClient.getDeviceId(), valor))
        );

      //ATUADORES

        luzIcon = new LightIcon();
        JButton btnLuz = new JButton("Ligar/Desligar Luz");
        btnLuz.addActionListener(e -> {
            boolean novoEstado = !luzIcon.isLigada();
            luzIcon.setLigada(novoEstado);
            AreaLightingOrderEvent ordem = new AreaLightingOrderEvent(Areas.Kitchen, guiClient.getDeviceId(), novoEstado);
            String desc = (novoEstado ? "Lâmpada ligada" : "Lâmpada desligada") + " (" + Areas.Kitchen + ")";
            marcarAcaoLocal(desc);
            registarAcaoHistorico(desc);
            publishEventAsync(ordem);
        });
        JPanel painelLuz = criarPainelAtuador("Iluminação", luzIcon, btnLuz);

        acIcon = new ACIcon();
        JButton btnAC = new JButton("Mudar Modo AC");
        btnAC.addActionListener(e -> {
            AirConditioningMode[] modos = AirConditioningMode.values();
            AirConditioningMode atual = acIcon.getModo();
            int proximoIndice = (atual == null) ? 0 : (atual.ordinal() + 1) % modos.length;
            AirConditioningMode novoModo = modos[proximoIndice];

            acIcon.setModo(novoModo);
            if (novoModo != AirConditioningMode.Desligado) {
                double tempAtual = acIcon.getTemperatura();
                double tempAlvo = (tempAtual >= 16.0 && tempAtual <= 30.0) ? tempAtual : 23.5;
                acIcon.setTemperatura(tempAlvo);
            }

            double tempEvento = (novoModo == AirConditioningMode.Desligado) ? 0.0 : acIcon.getTemperatura();
            AreaTemperatureOrderEvent ordem = new AreaTemperatureOrderEvent(Areas.LivingRoom, guiClient.getDeviceId(), tempEvento);
            String desc = "Ar condicionado em modo " + novoModo + " (" + Areas.LivingRoom + ")";
            marcarAcaoLocal(desc);
            registarAcaoHistorico(desc);
            publishEventAsync(ordem);
        });
        JPanel painelAC = criarPainelAtuador("Ar Condicionado", acIcon, btnAC);

        ventiladorIcon = new VentilatorIcon();
        JButton btnVentilador = new JButton("Ligar/Desligar Ventilador");
        btnVentilador.addActionListener(e -> {
            boolean novoEstado = !ventiladorIcon.isLigado();
            ventiladorIcon.setLigado(novoEstado);
            AreaVentilationOrderEvent ordem = new AreaVentilationOrderEvent(Areas.WC, guiClient.getDeviceId(), novoEstado);
            String desc = (novoEstado ? "Ventilador ligado" : "Ventilador desligado") + " (" + Areas.WC + ")";
            marcarAcaoLocal(desc);
            registarAcaoHistorico(desc);
            publishEventAsync(ordem);
        });
        JPanel painelVentilador = criarPainelAtuador("Ventilação", ventiladorIcon, btnVentilador);

        regaIcon = new IrrigationIcon();
        JButton btnRega = new JButton("Ligar/Desligar Rega");
        btnRega.addActionListener(e -> {
            boolean novoEstado = !regaIcon.isAtiva();
            regaIcon.setAtiva(novoEstado);
            regaIcon.setZona(1);
            regaIcon.setDuracao(15);
            AreaIrrigationOrderEvent ordem = new AreaIrrigationOrderEvent(Areas.Garden, guiClient.getDeviceId(), novoEstado);
            String desc = (novoEstado ? "Rega ligada" : "Rega desligada") + " (" + Areas.Garden + ")";
            marcarAcaoLocal(desc);
            registarAcaoHistorico(desc);
            publishEventAsync(ordem);
        });
        JPanel painelRega = criarPainelAtuador("Rega", regaIcon, btnRega);

        gridPrincipal.add(sensorTemp);
        gridPrincipal.add(sensorHumidadeAr);
        gridPrincipal.add(sensorSolo);
        gridPrincipal.add(sensorLuz);

        gridPrincipal.add(painelLuz);
        gridPrincipal.add(painelAC);
        gridPrincipal.add(painelVentilador);
        gridPrincipal.add(painelRega);

        //ÁREA DE MENSAGENS / LOGS + HISTÓRICO

        logArea = new JTextArea();
        logArea.setEditable(false);
        logArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));

        JScrollPane scrollLog = new JScrollPane(logArea);
        scrollLog.setPreferredSize(new Dimension(0, 160));

        JButton btnVerHistorico = new JButton("Ver Histórico");
        btnVerHistorico.addActionListener(e -> mostrarJanelaHistorico());

        JButton btnLimparLogs = new JButton("Limpar Logs");
        btnLimparLogs.addActionListener(e -> logArea.setText(""));

        JPanel painelBotoesTopo = new JPanel();
        painelBotoesTopo.add(btnVerHistorico);
        painelBotoesTopo.add(btnLimparLogs);

        JPanel topoLog = new JPanel(new BorderLayout());
        topoLog.add(painelBotoesTopo, BorderLayout.EAST);

        JPanel painelLogs = new JPanel(new BorderLayout(5, 5));
        painelLogs.setBorder(BorderFactory.createTitledBorder("Mensagens / Histórico"));
        painelLogs.add(topoLog, BorderLayout.NORTH);
        painelLogs.add(scrollLog, BorderLayout.CENTER);

        add(gridPrincipal, BorderLayout.CENTER);
        add(painelLogs, BorderLayout.SOUTH);

        redirecionarConsolaParaLog();

        pack();
        setLocationRelativeTo(null);
    }

    private void marcarAcaoLocal(String descricaoAcao) {
        synchronized (historyLock) {
            ultimaDescricaoLocal = descricaoAcao;
            ultimaDescricaoLocalMillis = System.currentTimeMillis();
        }
    }

    private boolean isEcoLocalRecente(String descricaoAcao) {
        synchronized (historyLock) {
            if (ultimaDescricaoLocal == null || !ultimaDescricaoLocal.equals(descricaoAcao)) {
                return false;
            }
            boolean recente = (System.currentTimeMillis() - ultimaDescricaoLocalMillis) <= 1500L;
            if (recente) {
                ultimaDescricaoLocal = null;
            }
            return recente;
        }
    }

    private void registarAcaoHistorico(String descricaoAcao) {
        String timestamp = LocalTime.now().format(TIME_FORMATTER);
        String entrada = descricaoAcao + " " + timestamp;

        synchronized (historyLock) {
            actionHistory.add(entrada);
        }

        System.out.println("[HISTÓRICO ATUADOR] " + entrada);
    }

    public List<String> getActionHistorySnapshot() {
        synchronized (historyLock) {
            return new ArrayList<>(actionHistory);
        }
    }

    private void mostrarJanelaHistorico() {
        List<String> registos = getActionHistorySnapshot();

        JDialog dialog = new JDialog(this, "Histórico de Ações do Atuador", false);
        dialog.setLayout(new BorderLayout(8, 8));

        JTextArea areaHistorico = new JTextArea();
        areaHistorico.setEditable(false);
        areaHistorico.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));

        if (registos.isEmpty()) {
            areaHistorico.setText("Sem ações registadas desde o arranque.");
        } else {
            StringBuilder sb = new StringBuilder();
            for (String linha : registos) {
                sb.append(linha).append(System.lineSeparator());
            }
            areaHistorico.setText(sb.toString());
        }

        JScrollPane scroll = new JScrollPane(areaHistorico);
        scroll.setPreferredSize(new Dimension(440, 240));

        JButton btnFechar = new JButton("Fechar");
        btnFechar.addActionListener(ev -> dialog.dispose());

        JPanel rodape = new JPanel();
        rodape.add(btnFechar);

        dialog.add(scroll, BorderLayout.CENTER);
        dialog.add(rodape, BorderLayout.SOUTH);
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private void encerrarSimulacao() {
        System.out.println("[GUI] A encerrar ligação e janela...");
        try {
            if (guiClient != null) {
                guiClient.closeConnection();
            }
        } catch (Exception ex) {
            System.err.println("[GUI] Erro ao fechar cliente: " + ex.getMessage());
        } finally {
            dispose();
        }
    }

    private void redirecionarConsolaParaLog() {
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;

        PrintStream guiOut = new PrintStream(new OutputStream() {
            @Override
            public void write(int b) {
                originalOut.write(b);
                appendLog(String.valueOf((char) b));
            }

            @Override
            public void write(byte[] b, int off, int len) {
                originalOut.write(b, off, len);
                appendLog(new String(b, off, len, StandardCharsets.UTF_8));
            }
        }, true, StandardCharsets.UTF_8);

        PrintStream guiErr = new PrintStream(new OutputStream() {
            @Override
            public void write(int b) {
                originalErr.write(b);
                appendLog(String.valueOf((char) b));
            }

            @Override
            public void write(byte[] b, int off, int len) {
                originalErr.write(b, off, len);
                appendLog(new String(b, off, len, StandardCharsets.UTF_8));
            }
        }, true, StandardCharsets.UTF_8);

        System.setOut(guiOut);
        System.setErr(guiErr);
    }

    private void appendLog(String texto) {
        if (texto == null || texto.isEmpty()) {
            return;
        }
        SwingUtilities.invokeLater(() -> {
            logArea.append(texto);
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }

    private void publishEventAsync(Event event) {
        new Thread(() -> {
            try {
                guiClient.sendEvent(event);
                System.out.println("[GUI -> SERVER] " + event);
            } catch (IOException ex) {
                System.err.println("[GUI] Falha ao enviar evento: " + ex.getMessage());
            }
        }, "GuiSender").start();
    }

    public void applyOrderEvent(Event event) {
        SwingUtilities.invokeLater(() -> {
            if (event instanceof AreaLightingOrderEvent order) {
                luzIcon.setLigada(order.isTurnOn());
                String desc = (order.isTurnOn() ? "Lâmpada ligada" : "Lâmpada desligada") + " (" + order.getArea() + ")";
                if (!isEcoLocalRecente(desc)) {
                    registarAcaoHistorico(desc);
                }
            } else if (event instanceof AreaTemperatureOrderEvent order) {
                double tempAlvo = order.getTargetTemperature();
                AirConditioningMode modoResultante;
                if (tempAlvo < 16.0 || tempAlvo > 30.0) {
                    modoResultante = AirConditioningMode.Desligado;
                    acIcon.setModo(modoResultante);
                } else {
                    acIcon.setTemperatura(tempAlvo);
                    if (tempAlvo > 24.0) {
                        modoResultante = AirConditioningMode.Frio;
                    } else if (tempAlvo < 21.0) {
                        modoResultante = AirConditioningMode.Aquecimento;
                    } else {
                        modoResultante = AirConditioningMode.Ventilação;
                    }
                    acIcon.setModo(modoResultante);
                }
                String desc = "Ar condicionado em modo " + modoResultante + " (" + order.getArea() + ")";
                if (!isEcoLocalRecente(desc)) {
                    registarAcaoHistorico(desc);
                }
            } else if (event instanceof AreaVentilationOrderEvent order) {
                ventiladorIcon.setLigado(order.getStartVentilation());
                String desc = (order.getStartVentilation() ? "Ventilador ligado" : "Ventilador desligado") + " (" + order.getArea() + ")";
                if (!isEcoLocalRecente(desc)) {
                    registarAcaoHistorico(desc);
                }
            } else if (event instanceof AreaIrrigationOrderEvent order) {
                regaIcon.setAtiva(order.isStartIrrigation());
                String desc = (order.isStartIrrigation() ? "Rega ligada" : "Rega desligada") + " (" + order.getArea() + ")";
                if (!isEcoLocalRecente(desc)) {
                    registarAcaoHistorico(desc);
                }
            }
        });
    }

    private JPanel criarPainelAtuador(String titulo, JComponent icone, JButton botao) {
        JPanel painel = new JPanel(new BorderLayout(5, 5));
        painel.setBorder(BorderFactory.createTitledBorder(titulo));
        painel.add(icone, BorderLayout.CENTER);
        painel.add(botao, BorderLayout.SOUTH);
        return painel;
    }

    private static class GuiBridgeClient extends Client {
        private GUIEventSimulation gui;

        public GuiBridgeClient(iscot.enums.Type type, Areas area) {
            super(type, area);
        }

        public void setGui(GUIEventSimulation gui) {
            this.gui = gui;
        }

        @Override
        protected void onEventReceived(Event event) {
            try {
                if (gui != null) {
                    gui.applyOrderEvent(event);
                    sendReceptionConfirmation(event, ReceptionConfirmationMessage.Status.OK);
                } else {
                    sendReceptionConfirmation(event, ReceptionConfirmationMessage.Status.NOK);
                }
            } catch (RuntimeException ex) {
                sendReceptionConfirmation(event, ReceptionConfirmationMessage.Status.NOK);
                throw ex;
            } finally {
                sendConsumptionAck();
            }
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

    private static iscot.enums.Type parseDeviceType(String raw) {
        for (iscot.enums.Type t : iscot.enums.Type.values()) {
            if (t.name().equalsIgnoreCase(raw)) {
                return t;
            }
        }
        throw new IllegalArgumentException(
                "Tipo de dispositivo inválido '" + raw + "'. Válidos: " + Arrays.toString(iscot.enums.Type.values())
        );
    }

    public static void main(String[] args) throws Exception {
        String host = null;
        int port = Server.PORTO;
        Areas area = Areas.Kitchen;
        iscot.enums.Type deviceType = iscot.enums.Type.ACTUATOR;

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
                deviceType = parseDeviceType(args[3].trim());
            }
        } catch (IllegalArgumentException ex) {
            System.err.println("[ARGS] " + ex.getMessage());
            System.err.println("Uso: java iscot.client.gui.GUIEventSimulation [IP] [PORT] [Area] [Type]");
            System.exit(1);
            return;
        }

        GuiBridgeClient client = new GuiBridgeClient(deviceType, area);
        client.connectToServer(host, port);
        if (!client.registerWithServer()) {
            System.err.println("[GUI] Registo recusado pelo servidor.");
            return;
        }
        client.startListening();

        SwingUtilities.invokeLater(() -> {
            GUIEventSimulation gui = new GUIEventSimulation(client);
            client.setGui(gui);
            gui.setVisible(true);
        });
    }
}