package com.ildemselcuk.smartcatalog.grpc;

import java.util.function.Supplier;

import com.ildemselcuk.smartcatalog.exception.DuplicateIdentifierException;
import com.ildemselcuk.smartcatalog.exception.RequestValidationException;
import com.ildemselcuk.smartcatalog.exception.ResourceNotFoundException;

import io.grpc.Status;
import io.grpc.stub.StreamObserver;

final class GrpcResponseHandler {

    private GrpcResponseHandler() {
    }

    static <T> void complete(StreamObserver<T> observer, Supplier<T> operation) {
        try {
            observer.onNext(operation.get());
            observer.onCompleted();
        } catch (RequestValidationException error) {
            observer.onError(Status.INVALID_ARGUMENT
                    .withDescription(error.getMessage())
                    .asRuntimeException());
        } catch (DuplicateIdentifierException error) {
            observer.onError(Status.ALREADY_EXISTS
                    .withDescription(error.getMessage())
                    .asRuntimeException());
        } catch (ResourceNotFoundException error) {
            observer.onError(Status.NOT_FOUND
                    .withDescription(error.getMessage())
                    .asRuntimeException());
        } catch (RuntimeException error) {
            observer.onError(Status.INTERNAL
                    .withDescription("Unexpected server error")
                    .withCause(error)
                    .asRuntimeException());
        }
    }
}

