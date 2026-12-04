package iscot.server;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.util.ArrayDeque;
import java.util.Deque;

import iscot.enums.Areas;
import iscot.enums.Type;
import iscot.events.Event;

public class Connection implements Runnable{

    private ObjectInputStream in;
    private ObjectOutputStream out;
    private Socket socket;
    private Server server;
    
    private Areas area;
    private Type type;
    
    private Deque<ModifiedCountdownLatch> pendingLatches = new ArrayDeque<>();


    public Connection(Server server, Socket socket) {
        this.server = server;
        this.socket = socket;
    }

    public void run() {
        try {
            doConnections(socket);
            registerClient();

            serve();
        } catch (ClassNotFoundException | IOException e) {
            e.printStackTrace();
        }
    }

    private void registerClient() throws ClassNotFoundException, IOException {
        Event event = (Event) in.readObject();
        this.type = event.getType();
        this.area = event.getArea();

        System.out.println(event);
    }

    private void doConnections(Socket socket) throws IOException {
        this.out = new ObjectOutputStream(socket.getOutputStream());
        this.in = new ObjectInputStream(socket.getInputStream());
    }

    public Areas getArea() {
        return this.area;
    }

    public Type getType() {
        return this.type;
    }

    public synchronized void sendEvent(Event e) throws IOException {
        this.out.writeObject(e);
        this.out.flush();

        pendingLatches.pollFirst().countDown();
    }

    public void attachLatch(ModifiedCountdownLatch latch) {
        this.pendingLatches.add(latch);
    }

    public void removeLatch(ModifiedCountdownLatch latch) {
        this.pendingLatches.remove(latch);
    }

    private void serve() throws IOException, ClassNotFoundException {
        while(true) {
            Event event = (Event) in.readObject();
            server.addEvent(event.getArea(), event);
            
            //System.out.println("Menssagem do cliente:" + event);
        }
    }
}
