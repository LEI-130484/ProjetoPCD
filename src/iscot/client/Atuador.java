package iscot.client;

import iscot.enums.Areas;
import iscot.enums.Type;

public abstract class Atuador extends Client {

    public Atuador(Areas area) {
        super(Type.ACTUATOR, area);
    }
}