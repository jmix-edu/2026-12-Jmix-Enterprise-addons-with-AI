package com.company.wagonrepair.entity.validation;

import com.company.wagonrepair.entity.Repair;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.time.LocalDate;

/**
 * Проверяет, что дата окончания ремонта не раньше даты начала.
 * Читает только собственные поля сущности, ссылки не загружает.
 */
public class RepairDatesValidator implements ConstraintValidator<ValidRepairDates, Repair> {

    @Override
    public boolean isValid(Repair repair, ConstraintValidatorContext context) {
        if (repair == null) {
            return true;
        }
        LocalDate startDate = repair.getStartDate();
        LocalDate endDate = repair.getEndDate();
        if (startDate == null || endDate == null) {
            return true;
        }
        return !endDate.isBefore(startDate);
    }
}
