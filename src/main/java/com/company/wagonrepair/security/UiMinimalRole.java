package com.company.wagonrepair.security;

import io.jmix.security.model.SecurityScope;
import io.jmix.security.role.annotation.ResourceRole;
import io.jmix.security.role.annotation.SpecificPolicy;
import io.jmix.securityflowui.role.UiFilterRole;
import io.jmix.securityflowui.role.UiMinimalPolicies;
import io.jmix.securityflowui.role.annotation.ViewPolicy;

@ResourceRole(name = "UI: minimal access", code = UiMinimalRole.CODE, scope = SecurityScope.UI)
/**
 * Минимальный доступ к UI для всех учебных ролей. Включает встроенную роль фильтра
 * (flowui-filter): без неё нельзя добавить условие в genericFilter.
 */
public interface UiMinimalRole extends UiMinimalPolicies, UiFilterRole {

    String CODE = "ui-minimal";

    @ViewPolicy(viewIds = "wr_MainView")
    void main();

    @ViewPolicy(viewIds = "wr_LoginView")
    @SpecificPolicy(resources = "ui.loginToUi")
    void login();
}
