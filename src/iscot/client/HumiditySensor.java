package iscot.client;

import java.awt.BorderLayout;
import java.io.IOException;

import javax.swing.JFrame;
import javax.swing.JPanel;

import iscot.client.gui.SensorControl;
import iscot.enums.Areas;
import iscot.events.SensorEvents.HumiditySensorEvent;

public class HumiditySensor extends Sensor {

	public HumiditySensor(Areas area) {
		super(area);
	}

	/**
	 * @param args server address, port and area name
	 */
	public static void main(String[] args)
			throws NumberFormatException, InterruptedException, IOException, ClassNotFoundException {
		if (args.length != 3) {
			System.err.println("Invalid arguments! Expected: <host> <port> <area>");
			return;
		}

		String host = args[0];
		int port = Integer.parseInt(args[1]);
		HumiditySensor sensor = new HumiditySensor(Areas.valueOf(args[2]));

		sensor.connectToServer(host, port);
		if (!sensor.registerWithServer()) {
			return;
		}
		sensor.startListening();

		JFrame janela = new JFrame("Humidade em " + sensor.getArea());
		janela.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

		// Criar os componentes gráficos
		JPanel painel = new JPanel();
		painel.setLayout(new BorderLayout());
		SensorControl sensorControl = new SensorControl(
				"☀", "Humidade - " + sensor.getArea(), "%",
				0, 100, 1, 50,
				valor -> {
					System.out.println("Mudou para: " + valor);
					try {
						sensor.sendEvent(new HumiditySensorEvent(sensor.getArea(), sensor.getDeviceId(), valor));
					} catch (IOException e) {
						e.printStackTrace();
					}
				});
		painel.add(sensorControl, BorderLayout.CENTER);
		janela.setContentPane(painel);
		janela.setLocation(600, 400);
		janela.pack();
		janela.setMinimumSize(janela.getSize());
		janela.setVisible(true);
	}
}