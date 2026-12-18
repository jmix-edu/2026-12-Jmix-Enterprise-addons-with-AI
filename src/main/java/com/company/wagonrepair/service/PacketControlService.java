package com.company.wagonrepair.service;

import com.company.wagonrepair.entity.DocumentPacket;
import com.company.wagonrepair.entity.PacketStatus;
import io.jmix.core.UnconstrainedDataManager;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.runtime.Execution;
import org.flowable.engine.runtime.ProcessInstance;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.Map;

/**
 * Процесс «Контроль пакета документов» и его связь с внешней системой
 * документооборота (на стенде её изображает {@code PacketStatusSimulator}).
 * <p>
 * Внешняя система ничего не знает о процессе: она только меняет статус пакета.
 * Слушатель изменения пакета зовёт {@link #onStatusChanged}, а здесь статус
 * превращается в сообщение процессу. Ключ сопоставления - номер пакета, он же
 * бизнес-ключ экземпляра.
 * <ul>
 *     <li>«Отправлен» - стартовое сообщение {@value #MSG_SENT}, если процесса по
 *     пакету ещё нет (повторная отправка из самого процесса новый не запускает);</li>
 *     <li>«Подписан» - {@value #MSG_SIGNED};</li>
 *     <li>«Нарушения» - {@value #MSG_VIOLATIONS}.</li>
 * </ul>
 * Если процесс сейчас не ждёт этого сообщения (пакет отправлен до запуска
 * приложения, или депо ещё правит нарушения), статус просто записывается,
 * сообщение никому не доставляется.
 */
@Component("packetControl")
public class PacketControlService {

    public static final String PROCESS_KEY = "packet-control";
    public static final String MSG_SENT = "packetSent";
    public static final String MSG_SIGNED = "packetSigned";
    public static final String MSG_VIOLATIONS = "packetViolations";
    public static final String VARIABLE = "packet";

    private static final Logger log = LoggerFactory.getLogger(PacketControlService.class);
    private static final String DEFAULT_TIMEOUT = "P2D";

    private final RuntimeService runtimeService;
    private final UnconstrainedDataManager dataManager;
    private final String answerTimeout;

    public PacketControlService(RuntimeService runtimeService,
                                UnconstrainedDataManager dataManager,
                                @Value("${wr.packet.answer-timeout:P2D}") String answerTimeout) {
        this.runtimeService = runtimeService;
        this.dataManager = dataManager;
        this.answerTimeout = answerTimeout == null || answerTimeout.isBlank() ? DEFAULT_TIMEOUT : answerTimeout;
    }

    /** Срок ожидания ответа внешней системы для таймера, ISO 8601. */
    public String answerTimeout() {
        return answerTimeout;
    }

    /**
     * Перевести смену статуса пакета в событие процесса. Вызывается внутри
     * транзакции сохранения пакета: статус и состояние процесса меняются вместе
     * или не меняются вовсе.
     */
    public void onStatusChanged(DocumentPacket packet) {
        PacketStatus status = packet.getStatus();
        if (status == null) {
            return;
        }
        switch (status) {
            case SENT -> startIfAbsent(packet);
            case SIGNED -> deliver(MSG_SIGNED, packet.getNumber());
            case VIOLATIONS -> deliver(MSG_VIOLATIONS, packet.getNumber());
            default -> {
            }
        }
    }

    public boolean hasActiveProcess(String packetNumber) {
        return runtimeService.createProcessInstanceQuery()
                .processDefinitionKey(PROCESS_KEY)
                .processInstanceBusinessKey(packetNumber)
                .count() > 0;
    }

    /** Задача процесса: депо исправило пакет и отправляет его снова. */
    public void resend(DocumentPacket packet) {
        setStatus(packet, PacketStatus.SENT);
    }

    /** Задача процесса: депо отзывает пакет, контроль завершается. */
    public void withdraw(DocumentPacket packet) {
        setStatus(packet, PacketStatus.REJECTED);
    }

    private void startIfAbsent(DocumentPacket packet) {
        if (hasActiveProcess(packet.getNumber())) {
            return;
        }
        runtimeService.startProcessInstanceByMessage(MSG_SENT, packet.getNumber(), Map.of(VARIABLE, packet));
    }

    private boolean deliver(String message, String packetNumber) {
        ProcessInstance instance = runtimeService.createProcessInstanceQuery()
                .processDefinitionKey(PROCESS_KEY)
                .processInstanceBusinessKey(packetNumber)
                .singleResult();
        // подписка на сообщение висит на дочернем исполнении, а бизнес-ключ - только
        // у самого экземпляра, поэтому ищем по идентификатору экземпляра
        Execution waiting = instance == null ? null : runtimeService.createExecutionQuery()
                .processInstanceId(instance.getId())
                .messageEventSubscriptionName(message)
                .singleResult();
        if (waiting == null) {
            log.debug("Пакет {}: сообщение {} никто не ждёт", packetNumber, message);
            return false;
        }
        runtimeService.messageEventReceived(message, waiting.getId());
        return true;
    }

    private void setStatus(DocumentPacket packet, PacketStatus status) {
        DocumentPacket fresh = dataManager.load(DocumentPacket.class).id(packet.getId()).one();
        fresh.setStatus(status);
        fresh.setStatusDate(OffsetDateTime.now());
        dataManager.save(fresh);
    }
}
