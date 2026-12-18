package com.company.wagonrepair.service;

import com.company.wagonrepair.entity.Depot;
import com.company.wagonrepair.entity.DocumentPacket;
import com.company.wagonrepair.entity.RepairClaim;
import com.company.wagonrepair.entity.User;
import com.company.wagonrepair.security.DepotEmployeeRole;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.securitydata.entity.RoleAssignmentEntity;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Кандидаты на задачи депо в процессах «Контроль пакета документов» и
 * «Гарантийный возврат»: сотрудники того депо, к которому относится пакет
 * или заявка. Если в депо никого нет, задача уходит дирекции, чтобы не
 * повиснуть без исполнителя.
 * <p>
 * Методы принимают сущность из переменной процесса и перечитывают нужные
 * ссылки сами: в переменной лежит отсоединённый экземпляр, его ссылки в
 * выражении BPMN могут быть не загружены.
 */
@Component("depotUserProvider")
public class DepotUserProvider {

    private final UnconstrainedDataManager dataManager;
    private final TechClaimUserProvider techClaimUserProvider;

    public DepotUserProvider(UnconstrainedDataManager dataManager, TechClaimUserProvider techClaimUserProvider) {
        this.dataManager = dataManager;
        this.techClaimUserProvider = techClaimUserProvider;
    }

    public List<String> forPacket(DocumentPacket packet) {
        Depot depot = dataManager.load(DocumentPacket.class)
                .id(packet.getId())
                .fetchPlan(plan -> plan.add("repair.depot"))
                .one()
                .getRepair()
                .getDepot();
        return employeesOrDirectors(depot);
    }

    public List<String> forClaim(RepairClaim claim) {
        Depot depot = dataManager.load(RepairClaim.class)
                .id(claim.getId())
                .fetchPlan(plan -> plan.add("depot"))
                .one()
                .getDepot();
        return employeesOrDirectors(depot);
    }

    List<String> employeesOrDirectors(@Nullable Depot depot) {
        List<String> employees = employeesOf(depot);
        return employees.isEmpty() ? techClaimUserProvider.directors() : employees;
    }

    public List<String> employeesOf(@Nullable Depot depot) {
        if (depot == null) {
            return List.of();
        }
        Set<String> depotRole = dataManager.load(RoleAssignmentEntity.class)
                .all()
                .list()
                .stream()
                .filter(assignment -> Objects.equals(DepotEmployeeRole.CODE, assignment.getRoleCode()))
                .map(RoleAssignmentEntity::getUsername)
                .collect(Collectors.toSet());
        if (depotRole.isEmpty()) {
            return List.of();
        }
        return dataManager.load(User.class)
                .query("select u from wr_User u where u.depot = :depot and u.active = true")
                .parameter("depot", depot)
                .list()
                .stream()
                .map(User::getUsername)
                .filter(depotRole::contains)
                .sorted()
                .toList();
    }
}
