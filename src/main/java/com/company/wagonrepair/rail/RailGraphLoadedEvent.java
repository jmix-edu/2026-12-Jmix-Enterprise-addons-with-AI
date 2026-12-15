package com.company.wagonrepair.rail;

import org.springframework.context.ApplicationEvent;

/**
 * Граф путей загружен: можно досчитать километры, которые не посчитались при старте.
 */
public class RailGraphLoadedEvent extends ApplicationEvent {

    public RailGraphLoadedEvent(Object source) {
        super(source);
    }
}
