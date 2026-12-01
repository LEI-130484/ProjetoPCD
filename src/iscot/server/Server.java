package iscot.server;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import iscot.enums.Areas;
import iscot.enums.Type;
import iscot.events.Event;
import iscot.events.HighLevelOrderEvent;
import iscot.events.ReceptionConfirmationMessage;
import iscot.events.RegistrationEvent;
import iscot.events.RegistrationResponseEvent;
import iscot.events.SensorEvent;

public class Server {
    public static final int PORTO = 8080;
    public static final int DEFAULT_QUEUE_CAPACITY = 100;
    public static final int DEFAULT_WAIT_PERIOD_MS = 5000;

    private final int queueCapacity;
    private final int waitPeriodMs;
    private final Map<Areas, AreaEventQueue> areaQueues = new EnumMap<>(Areas.class);

    private int nextDeviceId = 1;
    private final List<ClientSession> activeClients = new ArrayList<>();

    public Server() {
        this(DEFAULT_QUEUE_CAPACITY, DEFAULT_WAIT_PERIOD_MS);
    }

    public Server(int queueCapacity, int waitPeriodMs) {
        if (queueCapacity <= 0) {
            throw new IllegalArgumentException("queueCapacity must be > 0");
        }
        if (waitPeriodMs < 0) {
            throw new IllegalArgumentException("waitPeriodMs must be >= 0");
        }
        this.queueCapacity = queueCapacity;
        this.waitPeriodMs = waitPeriodMs;

        for (Areas area : Areas.values()) {
            areaQueues.put(area, new AreaEventQueue(area, this.queueCapacity));
        }

        startQueueConsumers();
    }

    private void startQueueConsumers() {
        for (Areas area : Areas.values()) {
            AreaEventQueue queue = areaQueues.get(area);
            Thread consumer = new Thread(() -> consumeAreaQueue(area, queue), "AreaConsumer-" + area);
            consumer.start();
        }
    }

    private void consumeAreaQueue(Areas area, AreaEventQueue queue) {
        try {
            while (!Thread.currentThread().isInterrupted()) {
                Event event = queue.take();
                dispatchAndWaitConsumption(area, event);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private synchronized int generateDeviceId() {
        return nextDeviceId++;
    }

    private synchronized void addClientSession(ClientSession session) {
        activeClients.add(session);
    }

    private synchronized void removeClientSession(ClientSession session) {
        activeClients.remove(session);
    }

    private synchronized List<ClientSession> getActiveSessionsSnapshot() {
        return new ArrayList<>(activeClients);
    }

    private boolean isInterestedSubscriber(ClientSession session, Areas area, Event event) {
        if (session.clientArea != area) {
            return false;
        }
        if (event instanceof SensorEvent) {
            return session.clientType == Type.DECIDER;
        }
        if (event instanceof HighLevelOrderEvent) {
            return session.clientType == Type.ACTUATOR;
        }
        return session.clientType == Type.DECIDER || session.clientType == Type.ACTUATOR;
    }

    private void dispatchAndWaitConsumption(Areas area, Event event) throws InterruptedException {
        List<ClientSession> subscribers = new ArrayList<>();
        for (ClientSession session : getActiveSessionsSnapshot()) {
            if (isInterestedSubscriber(session, area, event)) {
                subscribers.add(session);
            }
        }

        if (subscribers.isEmpty()) {
            return;
        }

        ModifiedCountdownLatch latch = new ModifiedCountdownLatch(subscribers.size());
        for (ClientSession target : subscribers) {
            target.attachPendingLatch(latch);
        }

        for (ClientSession target : subscribers) {
            target.sendEvent(event);
        }

        latch.await(waitPeriodMs);

        for (ClientSession target : subscribers) {
            target.clearPendingLatch(latch);
        }
    }

    private boolean isValidType(Type type) {
        return type == Type.SENSOR || type == Type.DECIDER || type == Type.ACTUATOR;
    }

    public void startServing(int port) throws IOException {
        try (ServerSocket ss = new ServerSocket(port)) {
            System.out.println("Servidor IscoT iniciado na porta " + port);
            while (true) {
                Socket socket = ss.accept();
                ClientSession session = new ClientSession(socket);
                Thread t = new Thread(session, "ClientHandler-Socket-" + socket.getPort());
                t.start();
            }
        }
    }

    private class ClientSession implements Runnable {
        private final Socket socket;
        private ObjectInputStream in;
        private ObjectOutputStream out;
        private final Object outLock = new Object();
        private final Object latchLock = new Object();
        private final Deque<ModifiedCountdownLatch> pendingLatches = new ArrayDeque<>();

        private int deviceId = -1;
        private Type clientType;
        private Areas clientArea;

        public ClientSession(Socket socket) {
            this.socket = socket;
        }

        public void attachPendingLatch(ModifiedCountdownLatch latch) {
            synchronized (latchLock) {
                pendingLatches.addLast(latch);
            }
        }

        public void clearPendingLatch(ModifiedCountdownLatch latch) {
            synchronized (latchLock) {
                pendingLatches.remove(latch);
            }
        }

        private void notifyConsumptionConfirmed() {
            ModifiedCountdownLatch latchToRelease;
            synchronized (latchLock) {
                latchToRelease = pendingLatches.pollFirst();
            }
            if (latchToRelease != null) {
                latchToRelease.countdown();
            }
        }

        public void sendEvent(Event event) {
            synchronized (outLock) {
                if (out == null) {
                    notifyConsumptionConfirmed();
                    return;
                }
                try {
                    out.reset();
                    out.writeObject(event);
                    out.flush();
                } catch (IOException e) {
                    System.err.println("Falha ao enviar evento para ID=" + deviceId + ": " + e.getMessage());
                    notifyConsumptionConfirmed();
                }
            }
        }

        private void sendAck(String ack) throws IOException {
            synchronized (outLock) {
                if (out != null) {
                    out.writeObject(ack);
                    out.flush();
                }
            }
        }

        @Override
        public void run() {
            try {
                synchronized (outLock) {
                    this.out = new ObjectOutputStream(socket.getOutputStream());
                    this.out.flush();
                }
                this.in = new ObjectInputStream(socket.getInputStream());

                Object firstObj = in.readObject();
                if (!(firstObj instanceof RegistrationEvent reg)) {
                    synchronized (outLock) {
                        out.writeObject(new RegistrationResponseEvent(
                                null, null, -1, false, "Primeiro evento tem de ser RegistrationEvent"));
                        out.flush();
                    }
                    return;
                }

                if (!isValidType(reg.getType()) || reg.getArea() == null) {
                    synchronized (outLock) {
                        out.writeObject(new RegistrationResponseEvent(
                                reg.getType(), reg.getArea(), -1, false,
                                "Tipo de cliente inválido ou não suportado: " + reg.getType()));
                        out.flush();
                    }
                    return;
                }

                this.clientType = reg.getType();
                this.clientArea = reg.getArea();
                this.deviceId = generateDeviceId();

                addClientSession(this);
                System.out.println("Cliente registado -> ID=" + deviceId
                        + ", Tipo=" + clientType + ", Area=" + clientArea);

                synchronized (outLock) {
                    out.writeObject(new RegistrationResponseEvent(
                            clientType, clientArea, deviceId, true, "Registo aceite"));
                    out.flush();
                }

                while (true) {
                    Object received = in.readObject();
                    if (received instanceof Event event) {
                        System.out.println("[ID " + deviceId + " | " + clientType + " | " + clientArea + "] " + event);

                        Areas targetArea = event.getArea() != null ? event.getArea() : clientArea;
                        AreaEventQueue targetQueue = areaQueues.get(targetArea);
                        if (targetQueue != null) {
                            targetQueue.put(event);
                        }

                        sendAck("Thx");
                    } else if (received instanceof String msg && "CONSUMED".equalsIgnoreCase(msg)) {
                        notifyConsumptionConfirmed();
                    } else if (received instanceof ReceptionConfirmationMessage confirmation) {
                        System.out.println("[CONFIRMAÇÃO] " + confirmation
                                + " (sessão ID=" + deviceId + ", área=" + clientArea + ")");
                        if (confirmation.getStatus() == ReceptionConfirmationMessage.Status.OK) {
                            notifyConsumptionConfirmed();
                        } else {
                            System.err.println("[CONFIRMAÇÃO NOK] Dispositivo ID=" + confirmation.getDeviceId()
                                    + " reportou NOK para " + confirmation.getEvent().getClass().getSimpleName());
                        }
                    }
                }

            } catch (EOFException e) {
                System.out.println("Cliente ID=" + deviceId + " desligou-se.");
            } catch (SocketException e) {
                System.out.println("Ligação encerrada para o cliente ID=" + deviceId + " (" + e.getMessage() + ")");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.out.println("Sessão do cliente ID=" + deviceId + " interrompida.");
            } catch (IOException | ClassNotFoundException e) {
                System.err.println("Erro na ligação do cliente ID=" + deviceId + ": " + e.getMessage());
            } finally {
                synchronized (latchLock) {
                    while (!pendingLatches.isEmpty()) {
                        ModifiedCountdownLatch leftover = pendingLatches.pollFirst();
                        if (leftover != null) {
                            leftover.countdown();
                        }
                    }
                }
                removeClientSession(this);
                try {
                    socket.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    public static void main(String[] args) {
        int port = PORTO;
        if (args.length >= 1) {
            port = Integer.parseInt(args[0]);
        }
        try {
            new Server().startServing(port);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}