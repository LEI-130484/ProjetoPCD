package iscot.events;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

public class ReceptionConfirmationMessage implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public enum Status {
        OK,
        NOK
    }

    private final Event event;
    private final int deviceId;
    private final Status status;

    public ReceptionConfirmationMessage(Event event, int deviceId, Status status) {
        this.event = Objects.requireNonNull(event, "event must not be null");
        this.deviceId = deviceId;
        this.status = Objects.requireNonNull(status, "status must not be null");
    }

    public Event getEvent() {
        return event;
    }

    public int getDeviceId() {
        return deviceId;
    }

    public Status getStatus() {
        return status;
    }

    @Override
    public String toString() {
        return "ReceptionConfirmationMessage{"
                + "event=" + event.getClass().getSimpleName()
                + ", deviceId=" + deviceId
                + ", status=" + status
                + '}';
    }
}