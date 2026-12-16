package com.company.wagonrepair.security;

import com.company.wagonrepair.entity.*;
import com.company.wagonrepair.view.techclaim.TechClaimDetailView;
import io.jmix.bpmflowui.security.role.BpmProcessActorRole;
import io.jmix.security.model.EntityAttributePolicyAction;
import io.jmix.reports.entity.Report;
import io.jmix.reports.entity.ReportExecution;
import io.jmix.reports.entity.ReportGroup;
import io.jmix.reports.entity.ReportTemplate;
import io.jmix.notificationsflowui.security.role.InAppNotificationReaderAccessRole;
import io.jmix.security.model.EntityPolicyAction;
import io.jmix.security.role.annotation.EntityAttributePolicy;
import io.jmix.security.role.annotation.EntityPolicy;
import io.jmix.security.role.annotation.ResourceRole;
import io.jmix.securityflowui.role.annotation.MenuPolicy;
import io.jmix.securityflowui.role.annotation.ViewPolicy;
import io.jmix.uiconstraints.annotation.UiComponentPolicy;
import io.jmix.uiconstraints.annotation.UiComponentPolicyAction;
import io.jmix.uiconstraints.annotation.UiComponentPolicyEffect;
import io.jmix.aitoolsflowui.security.role.AiToolsChatUserRole;
import io.jmix.webdavflowui.role.WebdavMinimalRole;

/**
 * Юрист: ведёт претензии и договоры, ремонты и заявки только смотрит.
 */
@ResourceRole(name = "Юрист", code = LawyerRole.CODE)
public interface LawyerRole extends WebdavMinimalRole, AiToolsChatUserRole, BpmProcessActorRole, InAppNotificationReaderAccessRole {

    String CODE = "lawyer";

    @EntityAttributePolicy(entityClass = RepairClaim.class, attributes = "*", action = EntityAttributePolicyAction.VIEW)
    @EntityPolicy(entityClass = RepairClaim.class, actions = EntityPolicyAction.READ)
    void repairClaim();

    @EntityAttributePolicy(entityClass = Repair.class, attributes = "*", action = EntityAttributePolicyAction.VIEW)
    @EntityPolicy(entityClass = Repair.class, actions = EntityPolicyAction.READ)
    void repair();

    @EntityAttributePolicy(entityClass = DocumentPacket.class, attributes = "*", action = EntityAttributePolicyAction.VIEW)
    @EntityPolicy(entityClass = DocumentPacket.class, actions = EntityPolicyAction.READ)
    void documentPacket();

    @EntityAttributePolicy(entityClass = TechClaim.class, attributes = "*", action = EntityAttributePolicyAction.MODIFY)
    @EntityPolicy(entityClass = TechClaim.class, actions = EntityPolicyAction.ALL)
    @EntityAttributePolicy(entityClass = TechClaimFile.class, attributes = "*", action = EntityAttributePolicyAction.MODIFY)
    @EntityPolicy(entityClass = TechClaimFile.class, actions = EntityPolicyAction.ALL)
    void techClaim();

    @EntityAttributePolicy(entityClass = Railway.class, attributes = "*", action = EntityAttributePolicyAction.VIEW)
    @EntityPolicy(entityClass = Railway.class, actions = EntityPolicyAction.READ)
    @EntityAttributePolicy(entityClass = Station.class, attributes = "*", action = EntityAttributePolicyAction.VIEW)
    @EntityPolicy(entityClass = Station.class, actions = EntityPolicyAction.READ)
    @EntityAttributePolicy(entityClass = Contractor.class, attributes = "*", action = EntityAttributePolicyAction.VIEW)
    @EntityPolicy(entityClass = Contractor.class, actions = EntityPolicyAction.READ)
    @EntityAttributePolicy(entityClass = Depot.class, attributes = "*", action = EntityAttributePolicyAction.VIEW)
    @EntityPolicy(entityClass = Depot.class, actions = EntityPolicyAction.READ)
    @EntityAttributePolicy(entityClass = Contract.class, attributes = "*", action = EntityAttributePolicyAction.MODIFY)
    @EntityPolicy(entityClass = Contract.class, actions = {EntityPolicyAction.READ, EntityPolicyAction.UPDATE})
    @EntityAttributePolicy(entityClass = Wagon.class, attributes = "*", action = EntityAttributePolicyAction.VIEW)
    @EntityPolicy(entityClass = Wagon.class, actions = EntityPolicyAction.READ)
    void dictionaries();

    // Письмо-претензия: ReportRunner ищет отчёт правами пользователя. Те же права, что у
    // роли report-run дополнения, но без пункта меню «Отчёты»
    @EntityAttributePolicy(entityClass = Report.class, attributes = "*", action = EntityAttributePolicyAction.VIEW)
    @EntityPolicy(entityClass = Report.class, actions = EntityPolicyAction.READ)
    @EntityAttributePolicy(entityClass = ReportGroup.class, attributes = "*", action = EntityAttributePolicyAction.VIEW)
    @EntityPolicy(entityClass = ReportGroup.class, actions = EntityPolicyAction.READ)
    @EntityAttributePolicy(entityClass = ReportTemplate.class, attributes = "*", action = EntityAttributePolicyAction.VIEW)
    @EntityPolicy(entityClass = ReportTemplate.class, actions = EntityPolicyAction.READ)
    @EntityPolicy(entityClass = ReportExecution.class, actions = {EntityPolicyAction.CREATE, EntityPolicyAction.UPDATE})
    void claimLetterReport();

    @UiComponentPolicy(viewClass = TechClaimDetailView.class, componentIds = "filesDataGrid.removeAction",
            action = UiComponentPolicyAction.ENABLED, effect = UiComponentPolicyEffect.DENY)
    void techClaimCard();

    @MenuPolicy(menuIds = {"wr_RepairClaim.list", "wr_RepairClaim.board", "wr_RepairClaim.waitingMap", "wr_Repair.list", "wr_DocumentPacket.list", "wr_DocumentPacket.board", "wr_TechClaim.list",
            "wr_Wagon.list", "wr_Depot.list", "wr_Contract.list", "wr_Contractor.list", "wr_Station.list", "wr_Railway.list"})
    @ViewPolicy(viewIds = {"wr_RepairClaim.list", "wr_RepairClaim.board", "wr_RepairClaim.waitingMap", "wr_RepairClaim.detail", "wr_Repair.list", "wr_Repair.detail",
            "wr_DocumentPacket.list", "wr_DocumentPacket.board", "wr_DocumentPacket.detail", "wr_TechClaim.list", "wr_TechClaim.detail",
            "wr_TechClaimFile.detail", "wr_Wagon.list", "wr_Wagon.detail", "wr_Depot.list", "wr_Depot.detail",
            "wr_Contract.list", "wr_Contract.detail", "wr_Contractor.list", "wr_Contractor.detail",
            "wr_Station.list", "wr_Station.detail", "wr_Railway.list", "wr_Railway.detail",
            "webdav_WebdavDocumentVersions.lookup", "webdav_WebdavShowDocumentVersions.detail"})
    void screens();

    // база знаний и ИИ-помощник (RAG): регламенты читают дирекция и юрист, правит дирекция
    @EntityPolicy(entityClass = KnowledgeArticle.class, actions = EntityPolicyAction.READ)
    @EntityAttributePolicy(entityClass = KnowledgeArticle.class, attributes = "*", action = EntityAttributePolicyAction.VIEW)
    @MenuPolicy(menuIds = {"wr_KnowledgeAssistantView", "wr_KnowledgeArticle.list"})
    @ViewPolicy(viewIds = {"wr_KnowledgeAssistantView", "wr_KnowledgeArticle.list", "wr_KnowledgeArticle.detail"})
    void knowledge();
}
