package iscot.events;

import iscot.enums.Areas;
import iscot.enums.Type;

public class RegistrationResponseEvent extends Event {
    private final boolean accepted;
    private final String message;

    public RegistrationResponseEvent(Type type, Areas area, int assignedId, boolean accepted, String message) {
        super(area, type, assignedId);
        this.accepted = accepted;
        this.message = message;
    }

    public int getAssignedId() {
        return getId();
    }

    public boolean isAccepted() {
        return accepted;
    }

    public String getMessage() {
        return message;
    }

    @Override
    public String toString() {
        return "RegistrationResponseEvent [Accepted=" + accepted
                + ", ID=" + getId()
                + ", Tipo=" + getType()
                + ", Area=" + getArea()
                + ", Msg=" + message + "]";
    }
}