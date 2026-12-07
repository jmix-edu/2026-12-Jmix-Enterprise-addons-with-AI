package com.company.wagonrepair.service;

import com.company.wagonrepair.security.DirectorateRole;
import com.company.wagonrepair.security.LawyerRole;
import io.jmix.bpm.provider.UserListProvider;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.securitydata.entity.RoleAssignmentEntity;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

/**
 * Кандидаты на задачи процесса «Претензия депо»: юристы и дирекция.
 * Роли читаются из назначений ролей, поэтому список живой: новый пользователь
 * с ролью сразу видит групповые задачи.
 */
@Component("techClaimUserProvider")
@UserListProvider(value = "techClaimUserProvider",
        description = "Пользователи с ролью юриста или дирекции")
public class TechClaimUserProvider {

    private final UnconstrainedDataManager dataManager;

    public TechClaimUserProvider(UnconstrainedDataManager dataManager) {
        this.dataManager = dataManager;
    }

    public List<String> lawyers() {
        return usersByRole(LawyerRole.CODE);
    }

    public List<String> directors() {
        return usersByRole(DirectorateRole.CODE);
    }

    private List<String> usersByRole(String roleCode) {
        return dataManager.load(RoleAssignmentEntity.class)
                .all()
                .list()
                .stream()
                .filter(assignment -> Objects.equals(roleCode, assignment.getRoleCode()))
                .map(RoleAssignmentEntity::getUsername)
                .distinct()
                .toList();
    }
}
