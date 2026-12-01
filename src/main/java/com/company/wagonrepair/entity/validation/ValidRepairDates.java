package com.company.wagonrepair.entity.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Кросс-полевая проверка дат ремонта: дата окончания не может быть раньше даты начала.
 */
@Documented
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = RepairDatesValidator.class)
public @interface ValidRepairDates {

    String message() default "{msg://com.company.wagonrepair.entity/Repair.dates.validation}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
