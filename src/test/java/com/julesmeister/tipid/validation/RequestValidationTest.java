package com.julesmeister.tipid.validation;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.julesmeister.tipid.error.InvalidRequestException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class RequestValidationTest {

    @Test
    void requirePresentReturnsTheOriginalValue() {
        Object value = new Object();
        assertSame(value, RequestValidation.requirePresent(value, "required"));
    }

    @Test
    void requirePresentRejectsNull() {
        assertEquals("required", assertThrows(InvalidRequestException.class,
                () -> RequestValidation.requirePresent(null, "required")).getMessage());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t", "\n"})
    void requireNotBlankRejectsNullAndWhitespace(String value) {
        assertEquals("required", assertThrows(InvalidRequestException.class,
                () -> RequestValidation.requireNotBlank(value, "required")).getMessage());
    }

    @Test
    void requireNotBlankPreservesValidInput() {
        assertEquals(" value ", RequestValidation.requireNotBlank(" value ", "required"));
    }

    @Test
    void requireChecksConditions() {
        assertDoesNotThrow(() -> RequestValidation.require(true, "invalid"));
        assertEquals("invalid", assertThrows(InvalidRequestException.class,
                () -> RequestValidation.require(false, "invalid")).getMessage());
    }
}
