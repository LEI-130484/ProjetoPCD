package iscot.client;

import iscot.enums.Areas;
import iscot.enums.Type;
import iscot.events.Event;
import iscot.events.HighLevelOrderEvents.AreaVentilationOrderEvent;

public class Ventilator extends Client {

	private boolean active;

	public Ventilator(Areas area) {
		super(Type.ACTUATOR, area);
	}

	public boolean isActive() {
		return active;
	}

	@Override
	protected void onEventReceived(Event event) {
		try {
			if (event instanceof AreaVentilationOrderEvent order) {
				if (order.getArea() == null || order.getArea() == getArea()) {
					this.active = order.getStartVentilation();
					System.out.println("[VENTILATOR ID=" + getDeviceId() + " | " + getArea() + "] Ventilação "
							+ (this.active ? "LIGADA" : "DESLIGADA"));
				}
			}
		} finally {
			sendConsumptionAck();
		}
	}
}