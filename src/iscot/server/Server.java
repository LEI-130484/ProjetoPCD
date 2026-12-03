package iscot.server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.EnumMap;
import java.util.LinkedList;
import java.util.Map;

import iscot.enums.Areas;
import iscot.events.Event;


public class Server {
    public final static int PORTO = 8080;

    private final Map<Areas, AreaEventQueue> areaQueues = new EnumMap<>(Areas.class);
    private final LinkedList<Connection> connections = new LinkedList<>();

    public Server(int queueCapacity) {
        for(Areas area: Areas.values()) {
            this.areaQueues.put(area, new AreaEventQueue(area, queueCapacity));
        }

    }

    public void startServing() throws IOException, ClassNotFoundException {
        ServerSocket ss = new ServerSocket(PORTO);

        try{
            while(true) {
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

    public static void main(String[] args) throws ClassNotFoundException, IOException {
        Server server = new Server(10);
        server.startServing();
    }

}
