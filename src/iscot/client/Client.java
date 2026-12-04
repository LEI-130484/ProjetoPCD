package iscot.client;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.InetAddress;
import java.net.Socket;

import iscot.enums.Areas;
import iscot.enums.Type;
import iscot.events.Event;
import iscot.events.RegistrationEvent;
import iscot.server.Server;

public abstract class Client {
    private ObjectInputStream in;
    private ObjectOutputStream out;
    private Socket socket; 

    private Type type;
    private Areas area;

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

    public void sendEvent(Event event) throws IOException, ClassNotFoundException {
        System.out.println("Enviei: " + event);
        getOutClient().writeObject(event);
        getOutClient().flush();
    }

    public void registerWithServer() throws IOException {
        getOutClient().writeObject(new RegistrationEvent(type, area, 0));
    }

    public void connectToServer() throws IOException {
        InetAddress server = InetAddress.getByName(null);
        this.socket = new Socket(server, Server.PORTO);

        this.out = new ObjectOutputStream(socket.getOutputStream());
        this.in = new ObjectInputStream(socket.getInputStream());
    }

    public void closeConnection() throws IOException {
        this.socket.close();
    }
}
