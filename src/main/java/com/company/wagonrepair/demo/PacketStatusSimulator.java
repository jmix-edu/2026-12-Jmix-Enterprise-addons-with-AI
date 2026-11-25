package com.company.wagonrepair.demo;

import com.company.wagonrepair.entity.DocumentPacket;
import com.company.wagonrepair.entity.PacketStatus;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.core.security.SystemAuthenticator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Заглушка внешней системы документооборота: раз в минуту двигает статусы
 * нескольких пакетов. Пользователь эти статусы не меняет, поэтому доска
 * пакетов в курсе - только для просмотра.
 */
@Component
@ConditionalOnProperty(name = "wr.packet-simulator.enabled", havingValue = "true", matchIfMissing = true)
public class PacketStatusSimulator {

    private final UnconstrainedDataManager dataManager;
    private final SystemAuthenticator systemAuthenticator;

    public PacketStatusSimulator(UnconstrainedDataManager dataManager, SystemAuthenticator systemAuthenticator) {
        this.dataManager = dataManager;
        this.systemAuthenticator = systemAuthenticator;
    }

    @Scheduled(initialDelay = 60_000, fixedDelay = 60_000)
    public void advance() {
        systemAuthenticator.runWithSystem(() -> {
            List<DocumentPacket> packets = dataManager.load(DocumentPacket.class)
                    .query("select p from wr_DocumentPacket p where p.status in :statuses")
                    .parameter("statuses", List.of(PacketStatus.CREATED.getId(), PacketStatus.SENT.getId()))
                    .maxResults(3)
                    .list();
            for (DocumentPacket packet : packets) {
                packet.setStatus(next(packet.getStatus()));
                packet.setStatusDate(OffsetDateTime.now());
            }
            dataManager.saveAll(packets);
        });
    }

    private PacketStatus next(PacketStatus status) {
        if (status == PacketStatus.CREATED) {
            return PacketStatus.SENT;
        }
        return ThreadLocalRandom.current().nextInt(4) == 0 ? PacketStatus.VIOLATIONS : PacketStatus.SIGNED;
    }
}
