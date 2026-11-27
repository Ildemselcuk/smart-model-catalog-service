package com.ildemselcuk.smartcatalog.grpc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.quarkus.test.junit.QuarkusTest;

@QuarkusTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CatalogGrpcIntegrationTest {

    private ManagedChannel channel;
    private SmartModelServiceGrpc.SmartModelServiceBlockingStub modelClient;
    private SmartFeatureServiceGrpc.SmartFeatureServiceBlockingStub featureClient;

    @BeforeAll
    void openChannel() {
        channel = ManagedChannelBuilder.forAddress("localhost", 9001)
                .usePlaintext()
                .build();
        modelClient = SmartModelServiceGrpc.newBlockingStub(channel);
        featureClient = SmartFeatureServiceGrpc.newBlockingStub(channel);
    }

    @AfterAll
    void closeChannel() throws InterruptedException {
        channel.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
    }

    @Test
    void createsGetsAndSearchesSmartModel() {
        String identifier = unique("camera");

        SmartModelResponse created = createModel(identifier, "Test Camera", "DEVICE", "CAMERA");
        SmartModelResponse found = modelClient.getSmartModel(GetSmartModelRequest.newBuilder()
                .setIdentifier(identifier)
                .build());
        SearchSmartModelsResponse search = modelClient.searchSmartModels(SearchSmartModelsRequest.newBuilder()
                .setName("Test Camera")
                .setType("DEVICE")
                .setCategory("CAMERA")
                .build());

        assertEquals(identifier, created.getModel().getIdentifier());
        assertEquals(created.getModel(), found.getModel());
        assertTrue(search.getModelsList().stream()
                .map(SmartModelMessage::getIdentifier)
                .anyMatch(identifier::equals));
    }

    @Test
    void rejectsDuplicateSmartModelIdentifier() {
        String identifier = unique("duplicate-model");
        createModel(identifier, "First Model", "DEVICE", "TEST");

        StatusRuntimeException error = assertThrows(
                StatusRuntimeException.class,
                () -> createModel(identifier, "Second Model", "SERVICE", "TEST"));
        assertEquals(Status.Code.ALREADY_EXISTS, error.getStatus().getCode());
    }

    @Test
    void validatesRequiredSmartModelFields() {
        CreateSmartModelRequest request = CreateSmartModelRequest.newBuilder()
                .setName("Missing Identifier")
                .setType("DEVICE")
                .setCategory("TEST")
                .build();

        StatusRuntimeException error = assertThrows(
                StatusRuntimeException.class,
                () -> modelClient.createSmartModel(request));
        assertEquals(Status.Code.INVALID_ARGUMENT, error.getStatus().getCode());
    }

    @Test
    void createsGetsAndSearchesSmartFeature() {
        String modelIdentifier = unique("feature-model");
        String featureIdentifier = unique("feature");
        createModel(modelIdentifier, "Feature Parent", "SERVICE", "TEST");

        SmartFeatureResponse created = featureClient.createSmartFeature(CreateSmartFeatureRequest.newBuilder()
                .setIdentifier(featureIdentifier)
                .setSmartModelIdentifier(modelIdentifier)
                .setName("Run Test Feature")
                .setType("COMMAND")
                .setCategory("TEST")
                .build());
        SmartFeatureResponse found = featureClient.getSmartFeature(GetSmartFeatureRequest.newBuilder()
                .setIdentifier(featureIdentifier)
                .build());
        SearchSmartFeaturesResponse search = featureClient.searchSmartFeatures(
                SearchSmartFeaturesRequest.newBuilder()
                        .setSmartModelIdentifier(modelIdentifier)
                        .setType("COMMAND")
                        .setCategory("TEST")
                        .build());
        SmartModelResponse parent = modelClient.getSmartModel(GetSmartModelRequest.newBuilder()
                .setIdentifier(modelIdentifier)
                .build());

        assertEquals(created.getFeature(), found.getFeature());
        assertEquals(
                java.util.List.of(featureIdentifier),
                search.getFeaturesList().stream().map(SmartFeatureMessage::getIdentifier).toList());
        assertEquals(
                java.util.List.of(featureIdentifier),
                parent.getModel().getFeaturesList().stream().map(SmartFeatureMessage::getIdentifier).toList());
    }

    @Test
    void rejectsFeatureForMissingSmartModel() {
        CreateSmartFeatureRequest request = CreateSmartFeatureRequest.newBuilder()
                .setIdentifier(unique("orphan-feature"))
                .setSmartModelIdentifier(unique("missing-model"))
                .setName("Orphan Feature")
                .setType("COMMAND")
                .setCategory("TEST")
                .build();

        StatusRuntimeException error = assertThrows(
                StatusRuntimeException.class,
                () -> featureClient.createSmartFeature(request));
        assertEquals(Status.Code.NOT_FOUND, error.getStatus().getCode());
    }

    @Test
    void returnsEmptyListWhenSearchHasNoMatch() {
        SearchSmartModelsResponse response = modelClient.searchSmartModels(SearchSmartModelsRequest.newBuilder()
                .setIdentifier(unique("does-not-exist"))
                .build());

        assertTrue(response.getModelsList().isEmpty());
    }

    private SmartModelResponse createModel(
            String identifier,
            String name,
            String type,
            String category) {
        return modelClient.createSmartModel(CreateSmartModelRequest.newBuilder()
                .setIdentifier(identifier)
                .setName(name)
                .setType(type)
                .setCategory(category)
                .build());
    }

    private static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID();
    }
}

