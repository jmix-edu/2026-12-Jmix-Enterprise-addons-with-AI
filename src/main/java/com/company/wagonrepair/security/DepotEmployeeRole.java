package com.company.wagonrepair.security;

import com.company.wagonrepair.entity.*;
import com.company.wagonrepair.view.techclaim.TechClaimDetailView;
import io.jmix.bpmflowui.security.role.BpmProcessActorRole;
import io.jmix.security.model.EntityAttributePolicyAction;
import io.jmix.security.model.EntityPolicyAction;
import io.jmix.security.role.annotation.EntityAttributePolicy;
import io.jmix.security.role.annotation.EntityPolicy;
import io.jmix.security.role.annotation.ResourceRole;
import io.jmix.securityflowui.role.annotation.MenuPolicy;
import io.jmix.securityflowui.role.annotation.ViewPolicy;
import io.jmix.uiconstraints.annotation.UiComponentPolicy;
import io.jmix.uiconstraints.annotation.UiComponentPolicyAction;
import io.jmix.uiconstraints.annotation.UiComponentPolicyEffect;

/**
 * Сотрудник депо: ведёт заявки и ремонты своего депо, претензии только смотрит.
 * Ограничение «только своё депо» - в роли {@link DepotOwnDataRole}.
 * Задачи процессов депо получает свои: устранить нарушения в пакете, подтвердить
 * дефект по гарантийной заявке, поэтому роль наследует {@link BpmProcessActorRole}.
 */
@ResourceRole(name = "Сотрудник депо", code = DepotEmployeeRole.CODE)
public interface DepotEmployeeRole extends BpmProcessActorRole {

    String CODE = "depot-employee";
    String ROW_LEVEL_CODE = DepotOwnDataRole.CODE;

    @EntityAttributePolicy(entityClass = RepairClaim.class, attributes = "*", action = EntityAttributePolicyAction.MODIFY)
    @EntityPolicy(entityClass = RepairClaim.class, actions = {EntityPolicyAction.CREATE, EntityPolicyAction.READ, EntityPolicyAction.UPDATE})
    void repairClaim();

    @EntityAttributePolicy(entityClass = Repair.class, attributes = "*", action = EntityAttributePolicyAction.MODIFY)
    @EntityPolicy(entityClass = Repair.class, actions = {EntityPolicyAction.CREATE, EntityPolicyAction.READ, EntityPolicyAction.UPDATE})
    void repair();

    @EntityAttributePolicy(entityClass = DocumentPacket.class, attributes = "*", action = EntityAttributePolicyAction.VIEW)
    @EntityPolicy(entityClass = DocumentPacket.class, actions = EntityPolicyAction.READ)
    void documentPacket();

    @EntityAttributePolicy(entityClass = TechClaim.class, attributes = "*", action = EntityAttributePolicyAction.VIEW)
    @EntityPolicy(entityClass = TechClaim.class, actions = EntityPolicyAction.READ)
    @EntityAttributePolicy(entityClass = TechClaimFile.class, attributes = "*", action = EntityAttributePolicyAction.VIEW)
    @EntityPolicy(entityClass = TechClaimFile.class, actions = EntityPolicyAction.READ)
    void techClaim();

    @EntityAttributePolicy(entityClass = Railway.class, attributes = "*", action = EntityAttributePolicyAction.VIEW)
    @EntityPolicy(entityClass = Railway.class, actions = EntityPolicyAction.READ)
    @EntityAttributePolicy(entityClass = Station.class, attributes = "*", action = EntityAttributePolicyAction.VIEW)
    @EntityPolicy(entityClass = Station.class, actions = EntityPolicyAction.READ)
    @EntityAttributePolicy(entityClass = Contractor.class, attributes = "*", action = EntityAttributePolicyAction.VIEW)
    @EntityPolicy(entityClass = Contractor.class, actions = EntityPolicyAction.READ)
    @EntityAttributePolicy(entityClass = Depot.class, attributes = "*", action = EntityAttributePolicyAction.VIEW)
    @EntityPolicy(entityClass = Depot.class, actions = EntityPolicyAction.READ)
    @EntityAttributePolicy(entityClass = Contract.class, attributes = "*", action = EntityAttributePolicyAction.VIEW)
    @EntityPolicy(entityClass = Contract.class, actions = EntityPolicyAction.READ)
    @EntityAttributePolicy(entityClass = Wagon.class, attributes = "*", action = EntityAttributePolicyAction.VIEW)
    @EntityPolicy(entityClass = Wagon.class, actions = EntityPolicyAction.READ)
    void dictionaries();

    @UiComponentPolicy(viewClass = TechClaimDetailView.class, componentIds = "amountField",
            action = UiComponentPolicyAction.VISIBLE, effect = UiComponentPolicyEffect.DENY)
    @UiComponentPolicy(viewClass = TechClaimDetailView.class, componentIds = "generateLetterButton",
            action = UiComponentPolicyAction.VISIBLE, effect = UiComponentPolicyEffect.DENY)
    void techClaimCard();

    @MenuPolicy(menuIds = {"wr_RepairClaim.list", "wr_RepairClaim.board", "wr_RepairClaim.waitingMap", "wr_Repair.list", "wr_DocumentPacket.list", "wr_DocumentPacket.board", "wr_TechClaim.list",
            "wr_Wagon.list", "wr_Depot.list", "wr_Contract.list", "wr_Contractor.list", "wr_Station.list", "wr_Railway.list"})
    @ViewPolicy(viewIds = {"wr_RepairClaim.list", "wr_RepairClaim.board", "wr_RepairClaim.waitingMap", "wr_RepairClaim.detail", "wr_Repair.list", "wr_Repair.detail",
            "wr_DocumentPacket.list", "wr_DocumentPacket.board", "wr_DocumentPacket.detail", "wr_TechClaim.list", "wr_TechClaim.detail",
            "wr_TechClaimFile.detail", "wr_Wagon.list", "wr_Wagon.detail", "wr_Depot.list", "wr_Depot.detail",
            "wr_Contract.list", "wr_Contract.detail", "wr_Contractor.list", "wr_Contractor.detail",
            "wr_Station.list", "wr_Station.detail", "wr_Railway.list", "wr_Railway.detail"})
    void screens();
}
