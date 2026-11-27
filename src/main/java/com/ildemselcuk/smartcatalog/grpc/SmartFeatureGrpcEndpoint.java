package com.ildemselcuk.smartcatalog.grpc;

import com.ildemselcuk.smartcatalog.application.SmartFeatureApplicationService;
import com.ildemselcuk.smartcatalog.mapper.CatalogMapper;

import io.grpc.stub.StreamObserver;
import io.quarkus.grpc.GrpcService;
import io.smallrye.common.annotation.Blocking;
import jakarta.inject.Inject;

@GrpcService
public class SmartFeatureGrpcEndpoint extends SmartFeatureServiceGrpc.SmartFeatureServiceImplBase {

    private final SmartFeatureApplicationService service;

    @Inject
    public SmartFeatureGrpcEndpoint(SmartFeatureApplicationService service) {
        this.service = service;
    }

    @Override
    @Blocking
    public void createSmartFeature(
            CreateSmartFeatureRequest request,
            StreamObserver<SmartFeatureResponse> responseObserver) {
        GrpcResponseHandler.complete(responseObserver, () -> SmartFeatureResponse.newBuilder()
                .setFeature(CatalogMapper.toMessage(service.create(
                        request.getIdentifier(),
                        request.getSmartModelIdentifier(),
                        request.getName(),
                        request.getType(),
                        request.getCategory())))
                .build());
    }

    @Override
    @Blocking
    public void getSmartFeature(
            GetSmartFeatureRequest request,
            StreamObserver<SmartFeatureResponse> responseObserver) {
        GrpcResponseHandler.complete(responseObserver, () -> SmartFeatureResponse.newBuilder()
                .setFeature(CatalogMapper.toMessage(service.get(request.getIdentifier())))
                .build());
    }

    @Override
    @Blocking
    public void searchSmartFeatures(
            SearchSmartFeaturesRequest request,
            StreamObserver<SearchSmartFeaturesResponse> responseObserver) {
        GrpcResponseHandler.complete(responseObserver, () -> SearchSmartFeaturesResponse.newBuilder()
                .addAllFeatures(service.search(
                                request.getSmartModelIdentifier(),
                                request.getIdentifier(),
                                request.getName(),
                                request.getType(),
                                request.getCategory())
                        .stream()
                        .map(CatalogMapper::toMessage)
                        .toList())
                .build());
    }
}

