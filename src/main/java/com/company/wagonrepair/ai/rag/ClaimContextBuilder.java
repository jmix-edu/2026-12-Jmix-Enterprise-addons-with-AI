package com.company.wagonrepair.ai.rag;

import com.company.wagonrepair.entity.Repair;
import com.company.wagonrepair.entity.TechClaim;
import com.company.wagonrepair.entity.TechClaimFile;
import io.jmix.core.AccessManager;
import io.jmix.core.DataManager;
import io.jmix.core.Messages;
import io.jmix.core.Metadata;
import io.jmix.core.accesscontext.EntityAttributeContext;
import io.jmix.core.metamodel.model.MetaClass;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Данные претензии для промпта. Загрузка через DataManager проверяет права на запись, но
 * не на отдельные атрибуты, поэтому каждый атрибут проверяется явно: что пользователю не
 * показывают на экране, не уходит и во внешнюю модель.
 */
@Component
public class ClaimContextBuilder {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final DataManager dataManager;
    private final AccessManager accessManager;
    private final Metadata metadata;
    private final Messages messages;

    public ClaimContextBuilder(DataManager dataManager, AccessManager accessManager,
                               Metadata metadata, Messages messages) {
        this.dataManager = dataManager;
        this.accessManager = accessManager;
        this.metadata = metadata;
        this.messages = messages;
    }

    public String describe(UUID claimId) {
        TechClaim claim = dataManager.load(TechClaim.class).id(claimId)
                .fetchPlan(fp -> fp.addFetchPlan("_base")
                        .add("contractor", "_base")
                        .add("originalRepair", r -> r.addFetchPlan("_base").add("depot", "_base"))
                        .add("repeatedRepair", r -> r.addFetchPlan("_base").add("depot", "_base"))
                        .add("files", "_base"))
                .one();
        StringBuilder sb = new StringBuilder();
        line(sb, "Претензия", claim.getNumber());
        if (canView(TechClaim.class, "stage") && claim.getStage() != null) {
            line(sb, "Этап", messages.getMessage(claim.getStage()));
        }
        if (canView(TechClaim.class, "stageDeadline") && claim.getStageDeadline() != null) {
            line(sb, "Срок этапа", claim.getStageDeadline().format(DATE));
        }
        if (canView(TechClaim.class, "amount") && claim.getAmount() != null) {
            line(sb, "Сумма претензии, руб.", money(claim.getAmount()));
        }
        if (canView(TechClaim.class, "contractor") && claim.getContractor() != null) {
            line(sb, "Контрагент (депо)", claim.getContractor().getName());
        }
        if (canView(TechClaim.class, "originalRepair") && claim.getOriginalRepair() != null) {
            line(sb, "Исходный ремонт", repair(claim.getOriginalRepair()));
        }
        if (canView(TechClaim.class, "repeatedRepair") && claim.getRepeatedRepair() != null) {
            line(sb, "Повторный ремонт", repair(claim.getRepeatedRepair()));
        }
        if (canView(TechClaim.class, "description") && claim.getDescription() != null) {
            line(sb, "Описание", claim.getDescription());
        }
        if (canView(TechClaim.class, "files") && claim.getFiles() != null && !claim.getFiles().isEmpty()) {
            line(sb, "Файлы", claim.getFiles().stream().map(TechClaimFile::getName).collect(Collectors.joining(", ")));
        }
        return sb.toString().strip();
    }

    private String repair(Repair repair) {
        StringBuilder sb = new StringBuilder(repair.getNumber());
        if (canView(Repair.class, "depot") && repair.getDepot() != null) {
            sb.append(", депо ").append(repair.getDepot().getName());
        }
        if (canView(Repair.class, "startDate") && repair.getStartDate() != null) {
            sb.append(", начало ").append(repair.getStartDate().format(DATE));
        }
        if (canView(Repair.class, "endDate") && repair.getEndDate() != null) {
            sb.append(", окончание ").append(repair.getEndDate().format(DATE));
        }
        if (canView(Repair.class, "cost") && repair.getCost() != null) {
            sb.append(", стоимость ").append(money(repair.getCost())).append(" руб.");
        }
        return sb.toString();
    }

    private boolean canView(Class<?> entityClass, String attribute) {
        MetaClass metaClass = metadata.getClass(entityClass);
        EntityAttributeContext context = new EntityAttributeContext(metaClass, attribute);
        accessManager.applyRegisteredConstraints(context);
        return context.canView();
    }

    private static String money(BigDecimal value) {
        return value.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
    }

    private static void line(StringBuilder sb, String name, String value) {
        sb.append("- ").append(name).append(": ").append(value).append('\n');
    }
}
