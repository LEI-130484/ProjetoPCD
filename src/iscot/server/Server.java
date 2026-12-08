package iscot.server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.EnumMap;
import java.util.LinkedList;
import java.util.Map;
import iscot.enums.Areas;
import iscot.enums.Type;
import iscot.events.Event;
import iscot.events.HighLevelOrderEvent;
import iscot.events.SensorEvent;


public class Server {
    public final static int PORTO = 8080;

    private final Map<Areas, AreaEventQueue> areaQueues = new EnumMap<>(Areas.class);
    private final LinkedList<Connection> connections = new LinkedList<>();

    private final int waitTime;

    public Server(int queueCapacity, int waitTime) {
        this.waitTime = waitTime;

        for(Areas area: Areas.values()) {
            this.areaQueues.put(area, new AreaEventQueue(area, queueCapacity));
        }

        for(Areas area: Areas.values()) {
            AreaEventQueue queue = this.areaQueues.get(area);
            Thread thread = new Thread(() -> consumeAreaQueue(area, queue), "AreaConsumer-" + area);
            thread.start();
        }
    }

    public void consumeAreaQueue(Areas area, AreaEventQueue queue) {
        try {
            while (!Thread.currentThread().isInterrupted()) {
                Event event = queue.take();
                System.out.println(event);
                dispatchAndWaitConsumption(area, event);
            }
        } catch (InterruptedException | IOException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void dispatchAndWaitConsumption(Areas area, Event event) throws IOException, InterruptedException {
        LinkedList<Connection> suitableConnections = getSuitableConnections(area, event);

        ModifiedCountdownLatch latch = new ModifiedCountdownLatch(suitableConnections.size());
        for(Connection c: suitableConnections) {
            c.attachLatch(latch);
        }

        for(Connection c: suitableConnections) {
            c.sendEvent(event);
        }

        latch.await(waitTime);
        for(Connection c: suitableConnections) {
            c.removeLatch(latch);
        }
    }

    public LinkedList<Connection> getSuitableConnections(Areas area, Event event) {
        LinkedList<Connection> list = new LinkedList<>();
        for(Connection connection: this.connections) {
            if(isSuitable(connection, area, event)) {
                list.add(connection);
            }
        }

        return list;
    }

    public boolean isSuitable(Connection connection, Areas area, Event event) {
        if(connection.getArea() != area) {
            return false;
        }

        if(event instanceof SensorEvent) {
            return connection.getType() == Type.DECIDER;
        }
        if(event instanceof HighLevelOrderEvent) {
            return connection.getType() == Type.ACTUATOR;
        }
        return false;
    }


    public void startServing() throws IOException, ClassNotFoundException {
        ServerSocket ss = new ServerSocket(PORTO);

        try {
            while (true) {
                Socket socket = ss.accept();

                Connection connection = new Connection(this, socket);
                this.connections.add(connection);
                Thread thread = new Thread(connection);
                thread.start();
            }
        } finally {
            ss.close();
        }
    }


    public void addEvent(Areas area, Event event) {
        try {
            this.areaQueues.get(area).put(event);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
    }

    public void removeClient(Connection connection) {
        System.out.println("removed a client");
        this.connections.remove(connection);
    }

    public static void main(String[] args) throws ClassNotFoundException, IOException {
        Server server = new Server(10, 10);
        server.startServing();
    }

}
