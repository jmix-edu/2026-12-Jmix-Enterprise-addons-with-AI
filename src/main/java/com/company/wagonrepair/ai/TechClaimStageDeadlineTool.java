package com.company.wagonrepair.ai;

import com.company.wagonrepair.entity.TechClaim;
import com.company.wagonrepair.entity.TechClaimStage;
import io.jmix.aitools.tool.AiToolStatusPublisher;
import com.company.wagonrepair.ai.links.EntityLinks;
import io.jmix.aitools.tool.JmixAiTool;
import io.jmix.core.DataManager;
import io.jmix.core.Messages;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Инструмент ассистента: претензии к депо, у которых срок этапа уже прошёл
 * или истекает в ближайшие N дней. Данные читаются через DataManager, поэтому
 * действуют права текущего пользователя, включая ограничение по своему депо.
 */
@Component
public class TechClaimStageDeadlineTool implements JmixAiTool {

    private static final int DEFAULT_DAYS = 7;
    private static final int MAX_ROWS = 50;
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final DataManager dataManager;
    private final Messages messages;
    private final AiToolStatusPublisher statusPublisher;

    public TechClaimStageDeadlineTool(DataManager dataManager,
                                      Messages messages,
                                      AiToolStatusPublisher statusPublisher) {
        this.dataManager = dataManager;
        this.messages = messages;
        this.statusPublisher = statusPublisher;
    }

    @Tool(name = "findClaimsWithDueStage",
            description = "Претензии к депо, у которых срок этапа уже прошёл или истекает в ближайшие N дней. " +
                    "Номера претензий в результате - ссылки Markdown на карточки, переноси их в ответ без изменений")
    public String findClaimsWithDueStage(
            @ToolParam(description = "На сколько дней вперёд смотреть; если не задано или меньше нуля - 7 дней")
            Integer days,
            ToolContext toolContext) {
        int horizon = days == null || days < 0 ? DEFAULT_DAYS : days;

        String message = "Ищу претензии с истекающим сроком этапа";
        statusPublisher.update(message, toolContext);

        LocalDate today = LocalDate.now();
        List<TechClaim> claims = dataManager.load(TechClaim.class)
                .query("select c from wr_TechClaim c" +
                        " where c.stageDeadline is not null" +
                        " and c.stage not in :terminal" +
                        " and c.stageDeadline <= :limit" +
                        " order by c.stageDeadline")
                .parameter("terminal", List.of(TechClaimStage.SATISFIED.getId(), TechClaimStage.REJECTED.getId()))
                .parameter("limit", today.plusDays(horizon))
                .fetchPlan(fp -> fp.addFetchPlan("_base").add("contractor"))
                .maxResults(MAX_ROWS + 1)
                .list();

        String answer = format(claims, today);
        statusPublisher.complete(message, claims.size() + " претензий", toolContext);
        return answer;
    }

    private String format(List<TechClaim> claims, LocalDate today) {
        if (claims.isEmpty()) {
            return "Таких претензий нет.";
        }
        boolean truncated = claims.size() > MAX_ROWS;
        String rows = claims.stream()
                .limit(MAX_ROWS)
                .map(claim -> formatRow(claim, today))
                .collect(Collectors.joining("\n"));
        if (truncated) {
            return rows + "\nПоказаны первые " + MAX_ROWS + " строк, есть ещё.";
        }
        return rows;
    }

    private String formatRow(TechClaim claim, LocalDate today) {
        String contractor = claim.getContractor() == null ? "" : claim.getContractor().getName();
        String stage = claim.getStage() == null ? "" : messages.getMessage(claim.getStage());
        String tail = deadlineTail(claim.getStageDeadline(), today);
        // номер - ссылкой на карточку: ассистент переносит её в ответ, пользователь переходит в один щелчок
        return EntityLinks.claimLink(claim) + " | " + contractor + " | " + stage + " | "
                + claim.getStageDeadline().format(DATE_FORMAT) + " | " + tail;
    }

    private String deadlineTail(LocalDate deadline, LocalDate today) {
        long overdueDays = ChronoUnit.DAYS.between(deadline, today);
        if (overdueDays > 0) {
            return "просрочен на " + overdueDays + " дн.";
        }
        if (overdueDays == 0) {
            return "срок сегодня";
        }
        return "осталось " + (-overdueDays) + " дн.";
    }
}
