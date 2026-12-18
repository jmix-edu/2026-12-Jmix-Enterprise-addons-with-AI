package com.company.wagonrepair.listener;

import com.company.wagonrepair.entity.DocumentPacket;
import com.company.wagonrepair.service.PacketControlService;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.core.event.EntityChangedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Смена статуса пакета - событие для процесса «Контроль пакета документов».
 * <p>
 * Слушатель синхронный и срабатывает до коммита: если процесс не смог принять
 * событие, откатится и запись статуса. Так статус пакета и состояние процесса
 * не расходятся. Цена: сбой в процессе остановит и запись из внешней системы,
 * она повторит её при следующем опросе.
 */
@Component
public class DocumentPacketEventListener {

    private final UnconstrainedDataManager dataManager;
    private final PacketControlService packetControl;

    public DocumentPacketEventListener(UnconstrainedDataManager dataManager, PacketControlService packetControl) {
        this.dataManager = dataManager;
        this.packetControl = packetControl;
    }

    @EventListener
    public void onPacketChanged(EntityChangedEvent<DocumentPacket> event) {
        // только смена статуса: пакеты, созданные сразу «отправленными» (демо-данные
        // при первом запуске), процесс не запускают, иначе стенд начнёт со шквала напоминаний
        if (event.getType() != EntityChangedEvent.Type.UPDATED || !event.getChanges().isChanged("status")) {
            return;
        }
        dataManager.load(event.getEntityId())
                .optional()
                .ifPresent(packetControl::onStatusChanged);
    }
}
