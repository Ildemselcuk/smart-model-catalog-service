package com.ildemselcuk.smartcatalog.application;

import java.sql.SQLException;

import jakarta.persistence.PersistenceException;

import org.hibernate.exception.ConstraintViolationException;

import com.ildemselcuk.smartcatalog.exception.DuplicateIdentifierException;

final class CreateOperationSupport {

    private static final int IDENTIFIER_MAX_LENGTH = 120;
    private static final String IDENTIFIER_PATTERN = "[A-Za-z0-9][A-Za-z0-9._:-]*";

    private CreateOperationSupport() {
    }

    static void requireIdentifier(String value, String field) {
        requireText(value, field, IDENTIFIER_MAX_LENGTH);
        if (!value.matches(IDENTIFIER_PATTERN)) {
            throw new com.ildemselcuk.smartcatalog.exception.RequestValidationException(
                    field + " must start with an alphanumeric character and contain only "
                            + "letters, digits, '.', '_', ':' or '-'");
        }
    }

    static void requireText(String value, String field, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new com.ildemselcuk.smartcatalog.exception.RequestValidationException(
                    field + " is required");
        }
        if (value.length() > maxLength) {
            throw new com.ildemselcuk.smartcatalog.exception.RequestValidationException(
                    field + " must not exceed " + maxLength + " characters");
        }
    }

    static void persistAndFlush(
            Runnable persistenceOperation,
            String resource,
            String identifier) {
        try {
            persistenceOperation.run();
        } catch (PersistenceException exception) {
            if (isUniqueConstraintViolation(exception)) {
                throw new DuplicateIdentifierException(resource, identifier);
            }
            throw exception;
        }
    }

    private static boolean isUniqueConstraintViolation(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation
                    && "23505".equals(violation.getSQLState())) {
                return true;
            }
            if (cause instanceof SQLException sqlException
                    && "23505".equals(sqlException.getSQLState())) {
                return true;
            }
        }
        return false;
    }
}
