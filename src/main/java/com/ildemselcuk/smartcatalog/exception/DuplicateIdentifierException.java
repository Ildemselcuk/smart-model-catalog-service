package com.ildemselcuk.smartcatalog.exception;

public class DuplicateIdentifierException extends RuntimeException {

    public DuplicateIdentifierException(String resource, String identifier) {
        super(resource + " already exists: " + identifier);
    }
}

