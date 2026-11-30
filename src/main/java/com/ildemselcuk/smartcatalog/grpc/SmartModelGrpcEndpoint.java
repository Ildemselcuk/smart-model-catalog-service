package com.ildemselcuk.smartcatalog.grpc;

import com.ildemselcuk.smartcatalog.application.SmartModelApplicationService;
import com.ildemselcuk.smartcatalog.mapper.CatalogMapper;

import io.grpc.stub.StreamObserver;
import io.quarkus.grpc.GrpcService;
import io.smallrye.common.annotation.Blocking;
import jakarta.inject.Inject;

@GrpcService
public class SmartModelGrpcEndpoint extends SmartModelServiceGrpc.SmartModelServiceImplBase {

    private final SmartModelApplicationService service;

    @Inject
    public SmartModelGrpcEndpoint(SmartModelApplicationService service) {
        this.service = service;
    }

    @Override
    @Blocking
    public void createSmartModel(
            CreateSmartModelRequest request,
            StreamObserver<SmartModelResponse> responseObserver) {
        GrpcResponseHandler.complete(responseObserver, () -> SmartModelResponse.newBuilder()
                .setModel(CatalogMapper.toMessage(service.create(
                        request.getIdentifier(),
                        request.getName(),
                        request.getType(),
                        request.getCategory())))
                .build());
    }

    @Override
    @Blocking
    public void getSmartModel(
            GetSmartModelRequest request,
            StreamObserver<SmartModelResponse> responseObserver) {
        GrpcResponseHandler.complete(responseObserver, () -> SmartModelResponse.newBuilder()
                .setModel(CatalogMapper.toMessage(service.get(request.getIdentifier())))
                .build());
    }

    @Override
    @Blocking
    public void searchSmartModels(
            SearchSmartModelsRequest request,
            StreamObserver<SearchSmartModelsResponse> responseObserver) {
        GrpcResponseHandler.complete(responseObserver, () -> {
            var page = service.searchPage(
                    request.getIdentifier(),
                    request.getName(),
                    request.getType(),
                    request.getCategory(),
                    request.getPageSize(),
                    request.getPageToken());

            return SearchSmartModelsResponse.newBuilder()
                    .addAllModels(page.models().stream().map(CatalogMapper::toMessage).toList())
                    .setNextPageToken(page.nextPageToken())
                    .build();
        });
    }
}
