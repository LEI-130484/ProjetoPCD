package iscot.client;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.InetAddress;
import java.net.Socket;

import iscot.enums.Areas;
import iscot.enums.Type;
import iscot.events.Event;
import iscot.events.ReceptionConfirmationMessage;
import iscot.events.RegistrationEvent;
import iscot.events.RegistrationResponseEvent;
import iscot.server.Server;

public abstract class Client {
    private ObjectInputStream in;
    private ObjectOutputStream out;
    private final Object outLock = new Object();
    private Socket socket;

    private final Type type;
    private final Areas area;
    private int deviceId = -1;

    private volatile boolean running = false;
    private Thread listenerThread;

    public Client(Type type, Areas area) {
        this.type = type;
        this.area = area;
    }

    public ObjectInputStream getInClient() {
        return in;
    }

    public ObjectOutputStream getOutClient() {
        return out;
    }

    public Areas getArea() {
        return this.area;
    }

    public Type getType() {
        return this.type;
    }

    public int getDeviceId() {
        return this.deviceId;
    }

    protected void setDeviceId(int deviceId) {
        this.deviceId = deviceId;
    }

    public void connectToServer() throws IOException {
        connectToServer(null, Server.PORTO);
    }

    public void connectToServer(String host, int port) throws IOException {
        InetAddress server = (host == null || host.isBlank())
                ? InetAddress.getByName(null)
                : InetAddress.getByName(host);
        this.socket = new Socket(server, port);

        synchronized (outLock) {
            this.out = new ObjectOutputStream(socket.getOutputStream());
            this.out.flush();
        }
        this.in = new ObjectInputStream(socket.getInputStream());
    }

    public boolean registerWithServer() throws IOException, ClassNotFoundException {
        synchronized (outLock) {
            out.writeObject(new RegistrationEvent(type, area, 0));
            out.flush();
        }

        Object resposta = in.readObject();
        if (resposta instanceof RegistrationResponseEvent resp) {
            if (resp.isAccepted()) {
                this.deviceId = resp.getAssignedId();
                System.out.println("Registado com sucesso! Device ID = " + this.deviceId);
                return true;
            } else {
                System.err.println("Registo recusado pelo servidor: " + resp.getMessage());
                closeConnection();
                return false;
            }
        }

        System.err.println("Resposta inesperada ao registo: " + resposta);
        closeConnection();
        return false;
    }

    public void sendEvent(Event event) throws IOException {
        sendObject(event);
    }

    public void sendObject(Object obj) throws IOException {
        synchronized (outLock) {
            if (out == null) {
                throw new IOException("Canal de saída não inicializado.");
            }
            out.reset();
            out.writeObject(obj);
            out.flush();
        }
    }

    protected void sendConsumptionAck() {
        synchronized (outLock) {
            if (out == null) {
                return;
            }
            try {
                out.writeObject("CONSUMED");
                out.flush();
            } catch (IOException e) {
                System.err.println("[Cliente ID=" + deviceId + "] Falha ao enviar confirmação CONSUMED: " + e.getMessage());
            }
        }
    }

    protected void sendReceptionConfirmation(Event event, ReceptionConfirmationMessage.Status status) {
        try {
            ReceptionConfirmationMessage confirmation =
                    new ReceptionConfirmationMessage(event, getDeviceId(), status);
            sendObject(confirmation);
        } catch (IOException e) {
            System.err.println("[CLIENT " + getDeviceId() + "] Falha ao enviar confirmação: " + e.getMessage());
        }
    }

    public void startListening() {
        if (running || in == null) {
            return;
        }
        running = true;
        listenerThread = new Thread(() -> {
            try {
                while (running) {
                    Object obj = in.readObject();
                    if (obj instanceof Event event) {
                        onEventReceived(event);
                    } else if (obj instanceof String msg) {
                        onMessageReceived(msg);
                    }
                }
            } catch (EOFException e) {
                if (running) {
                    System.out.println("Ligação encerrada pelo servidor (ID=" + deviceId + ").");
                }
            } catch (IOException | ClassNotFoundException e) {
                if (running) {
                    System.err.println("Erro na receção de dados (ID=" + deviceId + "): " + e.getMessage());
                }
            } finally {
                closeConnection();
            }
        }, "ClientListener-" + type + "-" + deviceId);
        listenerThread.start();
    }

    protected void onEventReceived(Event event) {
        System.out.println("[Cliente ID=" + deviceId + " | " + type + " | " + area + "] Recebeu evento: " + event);
    }

    protected void onMessageReceived(String message) {
        if (!"Thx".equals(message)) {
            System.out.println("[Cliente ID=" + deviceId + "] Mensagem: " + message);
        }
    }

    public void closeConnection() {
        running = false;
        try {
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (IOException ignored) {
        }
        try {
            if (in != null) {
                in.close();
            }
        } catch (IOException ignored) {
        }
        synchronized (outLock) {
            try {
                if (out != null) {
                    out.close();
                }
            } catch (IOException ignored) {
            }
        }
    }
}