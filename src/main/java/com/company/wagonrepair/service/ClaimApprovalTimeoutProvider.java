package com.company.wagonrepair.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Срок согласования претензии для таймера ветки напоминания.
 * Возвращает строку как есть: ISO 8601 разбирает сам движок процесса.
 */
@Component("claimApprovalTimeoutProvider")
public class ClaimApprovalTimeoutProvider {

    private static final String DEFAULT_TIMEOUT = "P3D";

    private final String timeout;

    public ClaimApprovalTimeoutProvider(
            @Value("${wr.claim.approval-timeout:P3D}") String timeout) {
        this.timeout = timeout == null || timeout.isBlank() ? DEFAULT_TIMEOUT : timeout;
    }

    public String approvalTimeout() {
        return timeout;
    }
}
