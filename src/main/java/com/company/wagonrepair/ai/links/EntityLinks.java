package com.company.wagonrepair.ai.links;

import com.company.wagonrepair.entity.Repair;
import com.company.wagonrepair.entity.TechClaim;
import io.jmix.core.DataManager;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Адреса карточек для ссылок в ответах ИИ. Словарь «номер - адрес» собирается через
 * DataManager под текущим пользователем: ограничения по строкам (депо видит только своё)
 * действуют, и ссылки на чужие записи в ответ не попадают.
 */
@Component
public class EntityLinks {

    private final DataManager dataManager;

    public EntityLinks(DataManager dataManager) {
        this.dataManager = dataManager;
    }

    public static String claimUrl(UUID id) {
        return "/techClaims/" + id;
    }

    public static String repairUrl(UUID id) {
        return "/repairs/" + id;
    }

    /** Номера претензий и ремонтов, которые видит текущий пользователь, и адреса их карточек. */
    public Map<String, String> visibleLinks() {
        Map<String, String> links = new HashMap<>();
        dataManager.load(TechClaim.class).all().fetchPlan(fp -> fp.add("number")).list()
                .forEach(c -> links.put(c.getNumber(), claimUrl(c.getId())));
        dataManager.load(Repair.class).all().fetchPlan(fp -> fp.add("number")).list()
                .forEach(r -> links.put(r.getNumber(), repairUrl(r.getId())));
        return links;
    }

    /** Ссылка Markdown на претензию: «[ПР-0005](/techClaims/...)». */
    public static String claimLink(TechClaim claim) {
        return "[" + claim.getNumber() + "](" + claimUrl(claim.getId()) + ")";
    }
}
