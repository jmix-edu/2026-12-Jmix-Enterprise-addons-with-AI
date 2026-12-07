package com.company.wagonrepair.report;

import com.company.wagonrepair.entity.Repair;
import com.company.wagonrepair.entity.TechClaim;
import io.jmix.core.TimeSource;
import io.jmix.reports.annotation.BandDef;
import io.jmix.reports.annotation.DataSetDef;
import io.jmix.reports.annotation.DataSetDelegate;
import io.jmix.reports.annotation.EntityParameterDef;
import io.jmix.reports.annotation.InputParameterDef;
import io.jmix.reports.annotation.ReportDef;
import io.jmix.reports.annotation.TemplateDef;
import io.jmix.reports.entity.DataSetType;
import io.jmix.reports.entity.ParameterType;
import io.jmix.reports.entity.ReportOutputType;
import io.jmix.reports.yarg.loaders.ReportDataLoader;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Письмо-претензия контрагенту по претензии к депо. Все поля шаблона -
 * строки: DOCX-форматтер не применяет форматы ячеек.
 */
@ReportDef(code = "claim-letter", name = "Письмо-претензия")
@TemplateDef(isDefault = true, code = "docx",
        filePath = "com/company/wagonrepair/report/claim-letter.docx",
        outputType = ReportOutputType.DOCX,
        outputNamePattern = "Письмо-претензия ${Claim.number}.docx")
@InputParameterDef(alias = "claim", name = "Претензия",
        type = ParameterType.ENTITY, required = true,
        entity = @EntityParameterDef(entityClass = TechClaim.class))
@BandDef(name = "Root", root = true)
@BandDef(name = "Claim", parent = "Root",
        dataSets = @DataSetDef(name = "claim", type = DataSetType.DELEGATE))
public class ClaimLetterReport {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final TimeSource timeSource;

    public ClaimLetterReport(TimeSource timeSource) {
        this.timeSource = timeSource;
    }

    @DataSetDelegate(name = "claim")
    public ReportDataLoader claimDataLoader() {
        return (reportQuery, parentBand, params) -> {
            TechClaim claim = (TechClaim) params.get("claim");
            if (claim == null) {
                return List.of();
            }

            Map<String, Object> row = new HashMap<>();
            row.put("number", text(claim.getNumber()));
            row.put("contractorName", claim.getContractor() == null
                    ? "" : text(claim.getContractor().getName()));
            row.put("contractorInn", claim.getContractor() == null
                    ? "" : text(claim.getContractor().getInn()));

            Repair repeated = claim.getRepeatedRepair();
            row.put("wagonNumber", repeated == null || repeated.getWagon() == null
                    ? "" : text(repeated.getWagon().getNumber()));
            row.put("repeatedRepairNumber", repeated == null ? "" : text(repeated.getNumber()));
            row.put("repeatedRepairStart", repeated == null ? "" : date(repeated.getStartDate()));

            Repair original = claim.getOriginalRepair();
            row.put("originalRepairNumber", original == null ? "" : text(original.getNumber()));
            row.put("originalDepotName", original == null || original.getDepot() == null
                    ? "" : text(original.getDepot().getName()));
            row.put("originalRepairEnd", original == null ? "" : date(original.getEndDate()));

            row.put("stageDeadline", date(claim.getStageDeadline()));
            row.put("amount", amount(claim.getAmount()));
            row.put("description", text(claim.getDescription()));
            row.put("today", timeSource.now().toLocalDate().format(DATE_FORMAT));
            return List.of(row);
        };
    }

    private static String text(String value) {
        return value == null ? "" : value;
    }

    private static String date(LocalDate value) {
        return value == null ? "" : value.format(DATE_FORMAT);
    }

    private static String amount(BigDecimal value) {
        return value == null ? "" : value.setScale(2, RoundingMode.HALF_UP).toPlainString()
                .replace('.', ',');
    }
}
