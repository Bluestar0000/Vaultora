package com.banking;

import com.banking.dto.AmountRequest;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class AmountRequestValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void negativeAmountIsInvalid() {
        assertThat(validator.validate(new AmountRequest(new BigDecimal("-5.00")))).isNotEmpty();
    }

    @Test
    void zeroAmountIsInvalid() {
        assertThat(validator.validate(new AmountRequest(BigDecimal.ZERO))).isNotEmpty();
    }

    @Test
    void missingAmountIsInvalid() {
        assertThat(validator.validate(new AmountRequest(null))).isNotEmpty();
    }

    @Test
    void moreThanTwoDecimalPlacesIsInvalid() {
        assertThat(validator.validate(new AmountRequest(new BigDecimal("10.123")))).isNotEmpty();
    }

    @Test
    void normalAmountIsValid() {
        assertThat(validator.validate(new AmountRequest(new BigDecimal("100.50")))).isEmpty();
    }
}