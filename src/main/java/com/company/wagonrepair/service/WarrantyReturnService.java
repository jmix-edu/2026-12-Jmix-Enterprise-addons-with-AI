package com.company.wagonrepair.service;

import com.company.wagonrepair.entity.Contract;
import com.company.wagonrepair.entity.Repair;
import com.company.wagonrepair.entity.RepairClaim;
import com.company.wagonrepair.entity.TechClaim;
import com.company.wagonrepair.entity.TechClaimStage;
import io.jmix.core.UnconstrainedDataManager;
import org.flowable.engine.delegate.BpmnError;
import org.flowable.engine.RuntimeService;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

/**
 * Процесс «Гарантийный возврат»: вагон снова отцеплен после ремонта, заявка
 * помечена как гарантийная. Пока депо подтверждает дефект, процесс параллельно
 * ищет договор с депо прошлого ремонта. Нет договора - ошибка процесса
 * {@value #ERROR_NO_CONTRACT}, проверки обрываются. Дефект подтверждён - процесс
 * заводит претензию и запускает для неё процесс «Претензия депо» как вызов
 * подпроцесса.
 */
@Component("warrantyReturn")
public class WarrantyReturnService {

    public static final String PROCESS_KEY = "warranty-return";
    public static final String VARIABLE = "repairClaim";
    public static final String ERROR_NO_CONTRACT = "NO_CONTRACT";
    public static final String CLAIM_NUMBER_PREFIX = "ГП-";

    private final UnconstrainedDataManager dataManager;
    private final RuntimeService runtimeService;

    public WarrantyReturnService(UnconstrainedDataManager dataManager, RuntimeService runtimeService) {
        this.dataManager = dataManager;
        this.runtimeService = runtimeService;
    }

    /** Почему процесс по заявке запустить нельзя, или {@code null}, если можно. */
    @Nullable
    public String whyCannotStart(RepairClaim claim) {
        if (claim.getId() == null || claim.getNumber() == null) {
            return "Заявка ещё не сохранена";
        }
        if (!Boolean.TRUE.equals(claim.getGuarantee())) {
            return "Заявка не гарантийная";
        }
        RepairClaim fresh = reload(claim);
        if (fresh.getPreviousRepair() == null) {
            return "Не указан прошлый ремонт";
        }
        Optional<Repair> repeated = repeatedRepair(fresh);
        if (repeated.isEmpty()) {
            return "По заявке ещё нет ремонта";
        }
        if (hasTechClaim(repeated.get())) {
            return "Претензия по этому ремонту уже заведена";
        }
        if (hasActiveProcess(claim.getNumber())) {
            return "Гарантийный возврат уже идёт";
        }
        return null;
    }

    public void start(RepairClaim claim) {
        String reason = whyCannotStart(claim);
        if (reason != null) {
            throw new IllegalStateException(reason);
        }
        runtimeService.startProcessInstanceByKey(PROCESS_KEY, claim.getNumber(), Map.of(VARIABLE, claim));
    }

    public boolean hasActiveProcess(String claimNumber) {
        return runtimeService.createProcessInstanceQuery()
                .processDefinitionKey(PROCESS_KEY)
                .processInstanceBusinessKey(claimNumber)
                .count() > 0;
    }

    /**
     * Сервисная задача процесса: номер договора с депо прошлого ремонта на тот
     * же вид ремонта, действующего на дату его начала. Нет договора - ошибка
     * процесса, её ловит граничное событие на подпроцессе проверок.
     */
    public String checkContract(RepairClaim claim) {
        Repair previous = reload(claim).getPreviousRepair();
        if (previous == null) {
            throw new BpmnError(ERROR_NO_CONTRACT, "У заявки " + claim.getNumber() + " нет прошлого ремонта");
        }
        return findContract(previous)
                .map(Contract::getNumber)
                .orElseThrow(() -> new BpmnError(ERROR_NO_CONTRACT,
                        "Нет договора с депо " + previous.getDepot().getName()
                                + " на вид ремонта " + previous.getRepairKind()
                                + " на дату " + previous.getStartDate()));
    }

    /** Сервисная задача процесса: претензия к депо прошлого ремонта. */
    public TechClaim createTechClaim(RepairClaim claim, String contractNumber) {
        RepairClaim fresh = reload(claim);
        Repair previous = fresh.getPreviousRepair();
        Repair repeated = repeatedRepair(fresh)
                .orElseThrow(() -> new IllegalStateException("По заявке " + fresh.getNumber() + " нет ремонта"));

        TechClaim techClaim = dataManager.create(TechClaim.class);
        techClaim.setNumber(CLAIM_NUMBER_PREFIX + fresh.getNumber());
        techClaim.setOriginalRepair(previous);
        techClaim.setRepeatedRepair(repeated);
        techClaim.setContractor(previous.getDepot().getContractor());
        techClaim.setAmount(repeated.getCost() != null ? repeated.getCost() : BigDecimal.ZERO);
        techClaim.setStage(TechClaimStage.PREPARATION);
        techClaim.setDescription("Гарантийный возврат по заявке " + fresh.getNumber()
                + ": вагон " + fresh.getWagon().getNumber()
                + " повторно отцеплен после ремонта " + previous.getNumber()
                + " в депо " + previous.getDepot().getName()
                + ". Договор " + contractNumber + ".");
        return dataManager.save(techClaim);
    }

    Optional<Contract> findContract(Repair previous) {
        return dataManager.load(Contract.class)
                .query("select c from wr_Contract c where c.depot = :depot and c.repairKind = :kind"
                        + " and (c.validFrom is null or c.validFrom <= :date)"
                        + " and (c.validTo is null or c.validTo >= :date)"
                        + " order by c.contractDate desc")
                .parameter("depot", previous.getDepot())
                .parameter("kind", previous.getRepairKind().getId())
                .parameter("date", previous.getStartDate())
                .maxResults(1)
                .optional();
    }

    private Optional<Repair> repeatedRepair(RepairClaim claim) {
        return dataManager.load(Repair.class)
                .query("select r from wr_Repair r where r.repairClaim = :claim order by r.startDate desc")
                .parameter("claim", claim)
                .maxResults(1)
                .optional();
    }

    private boolean hasTechClaim(Repair repeated) {
        return dataManager.load(TechClaim.class)
                .query("select t from wr_TechClaim t where t.repeatedRepair = :repair")
                .parameter("repair", repeated)
                .maxResults(1)
                .optional()
                .isPresent();
    }

    private RepairClaim reload(RepairClaim claim) {
        return dataManager.load(RepairClaim.class)
                .id(claim.getId())
                .fetchPlan(plan -> plan.addFetchPlan("_base")
                        .add("wagon", "_base")
                        .add("previousRepair", p -> p.addFetchPlan("_base").add("depot", d -> d.addFetchPlan("_base")
                                .add("contractor", "_base"))))
                .one();
    }
}
