package com.ildemselcuk.smartcatalog.grpc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import jakarta.inject.Inject;
import jakarta.persistence.EntityManagerFactory;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.quarkus.test.junit.QuarkusTest;

import com.ildemselcuk.smartcatalog.persistence.SmartFeatureRepository;
import com.ildemselcuk.smartcatalog.persistence.SmartModelEntity;
import com.ildemselcuk.smartcatalog.persistence.SmartModelRepository;

@QuarkusTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CatalogGrpcIntegrationTest {

    @Inject
    EntityManagerFactory entityManagerFactory;

    @Inject
    SmartModelRepository modelRepository;

    @Inject
    SmartFeatureRepository featureRepository;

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
    void paginatesSmartModelSearchAndReturnsNextPageToken() {
        String category = unique("PAGINATION");
        String prefix = unique("pagination-model");
        for (int i = 0; i < 5; i++) {
            createModel(prefix + "-" + i, "Pagination Model " + i, "DEVICE", category);
        }

        SearchSmartModelsResponse firstPage = modelClient.searchSmartModels(
                SearchSmartModelsRequest.newBuilder()
                        .setCategory(category)
                        .setPageSize(2)
                        .build());

        assertEquals(2, firstPage.getModelsCount());
        assertFalse(firstPage.getNextPageToken().isBlank());

        SearchSmartModelsResponse secondPage = modelClient.searchSmartModels(
                SearchSmartModelsRequest.newBuilder()
                        .setCategory(category)
                        .setPageSize(2)
                        .setPageToken(firstPage.getNextPageToken())
                        .build());

        assertEquals(2, secondPage.getModelsCount());
        assertFalse(secondPage.getNextPageToken().isBlank());

        SearchSmartModelsResponse thirdPage = modelClient.searchSmartModels(
                SearchSmartModelsRequest.newBuilder()
                        .setCategory(category)
                        .setPageSize(2)
                        .setPageToken(secondPage.getNextPageToken())
                        .build());

        assertEquals(1, thirdPage.getModelsCount());
        assertTrue(thirdPage.getNextPageToken().isBlank());

        List<String> identifiers = java.util.stream.Stream.of(
                        firstPage.getModelsList(),
                        secondPage.getModelsList(),
                        thirdPage.getModelsList())
                .flatMap(List::stream)
                .map(SmartModelMessage::getIdentifier)
                .toList();

        assertEquals(5, identifiers.size());
        assertEquals(5, identifiers.stream().distinct().count());
        assertEquals(identifiers.stream().sorted().toList(), identifiers);
    }

    @Test
    void rejectsInvalidSmartModelPageToken() {
        StatusRuntimeException error = assertThrows(
                StatusRuntimeException.class,
                () -> modelClient.searchSmartModels(SearchSmartModelsRequest.newBuilder()
                        .setPageToken("not-a-valid-token")
                        .build()));

        assertEquals(Status.Code.INVALID_ARGUMENT, error.getStatus().getCode());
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
    void rejectsSmartModelFieldsOutsideDatabaseLimits() {
        StatusRuntimeException longIdentifier = assertThrows(
                StatusRuntimeException.class,
                () -> createModel("a".repeat(121), "Valid Name", "DEVICE", "TEST"));
        assertEquals(Status.Code.INVALID_ARGUMENT, longIdentifier.getStatus().getCode());

        StatusRuntimeException longName = assertThrows(
                StatusRuntimeException.class,
                () -> createModel(unique("valid"), "n".repeat(201), "DEVICE", "TEST"));
        assertEquals(Status.Code.INVALID_ARGUMENT, longName.getStatus().getCode());

        StatusRuntimeException longType = assertThrows(
                StatusRuntimeException.class,
                () -> createModel(unique("valid"), "Valid Name", "t".repeat(81), "TEST"));
        assertEquals(Status.Code.INVALID_ARGUMENT, longType.getStatus().getCode());

        StatusRuntimeException longCategory = assertThrows(
                StatusRuntimeException.class,
                () -> createModel(unique("valid"), "Valid Name", "DEVICE", "c".repeat(81)));
        assertEquals(Status.Code.INVALID_ARGUMENT, longCategory.getStatus().getCode());

        StatusRuntimeException invalidIdentifier = assertThrows(
                StatusRuntimeException.class,
                () -> createModel("invalid identifier", "Valid Name", "DEVICE", "TEST"));
        assertEquals(Status.Code.INVALID_ARGUMENT, invalidIdentifier.getStatus().getCode());
    }

    @Test
    void rejectsSmartFeatureFieldsOutsideDatabaseLimits() {
        String modelIdentifier = unique("validation-model");
        createModel(modelIdentifier, "Validation Parent", "DEVICE", "TEST");

        StatusRuntimeException longName = assertThrows(
                StatusRuntimeException.class,
                () -> featureClient.createSmartFeature(CreateSmartFeatureRequest.newBuilder()
                        .setIdentifier(unique("feature"))
                        .setSmartModelIdentifier(modelIdentifier)
                        .setName("n".repeat(201))
                        .setType("QUERY")
                        .setCategory("TEST")
                        .build()));
        assertEquals(Status.Code.INVALID_ARGUMENT, longName.getStatus().getCode());

        StatusRuntimeException longIdentifier = assertThrows(
                StatusRuntimeException.class,
                () -> featureClient.createSmartFeature(CreateSmartFeatureRequest.newBuilder()
                        .setIdentifier("f".repeat(121))
                        .setSmartModelIdentifier(modelIdentifier)
                        .setName("Valid Feature")
                        .setType("QUERY")
                        .setCategory("TEST")
                        .build()));
        assertEquals(Status.Code.INVALID_ARGUMENT, longIdentifier.getStatus().getCode());

        StatusRuntimeException longType = assertThrows(
                StatusRuntimeException.class,
                () -> featureClient.createSmartFeature(CreateSmartFeatureRequest.newBuilder()
                        .setIdentifier(unique("feature"))
                        .setSmartModelIdentifier(modelIdentifier)
                        .setName("Valid Feature")
                        .setType("t".repeat(81))
                        .setCategory("TEST")
                        .build()));
        assertEquals(Status.Code.INVALID_ARGUMENT, longType.getStatus().getCode());

        StatusRuntimeException longCategory = assertThrows(
                StatusRuntimeException.class,
                () -> featureClient.createSmartFeature(CreateSmartFeatureRequest.newBuilder()
                        .setIdentifier(unique("feature"))
                        .setSmartModelIdentifier(modelIdentifier)
                        .setName("Valid Feature")
                        .setType("QUERY")
                        .setCategory("c".repeat(81))
                        .build()));
        assertEquals(Status.Code.INVALID_ARGUMENT, longCategory.getStatus().getCode());

        StatusRuntimeException invalidParentIdentifier = assertThrows(
                StatusRuntimeException.class,
                () -> featureClient.createSmartFeature(CreateSmartFeatureRequest.newBuilder()
                        .setIdentifier(unique("feature"))
                        .setSmartModelIdentifier("invalid parent id")
                        .setName("Valid Feature")
                        .setType("QUERY")
                        .setCategory("TEST")
                        .build()));
        assertEquals(Status.Code.INVALID_ARGUMENT, invalidParentIdentifier.getStatus().getCode());
    }

    @Test
    void concurrentSmartModelCreatesProduceOneSuccessAndOneAlreadyExists() throws Exception {
        String identifier = unique("concurrent-model");
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Status.Code> first = executor.submit(() -> concurrentCreate(start, identifier));
            Future<Status.Code> second = executor.submit(() -> concurrentCreate(start, identifier));
            start.countDown();

            List<Status.Code> results = List.of(
                    first.get(15, TimeUnit.SECONDS),
                    second.get(15, TimeUnit.SECONDS));

            assertEquals(1, results.stream().filter(Status.Code.OK::equals).count());
            assertEquals(1, results.stream().filter(Status.Code.ALREADY_EXISTS::equals).count());
            assertEquals(identifier, modelClient.getSmartModel(GetSmartModelRequest.newBuilder()
                    .setIdentifier(identifier)
                    .build()).getModel().getIdentifier());
        } finally {
            executor.shutdownNow();
        }
    }

    private Status.Code concurrentCreate(CountDownLatch start, String identifier) throws InterruptedException {
        start.await(10, TimeUnit.SECONDS);
        try {
            createModel(identifier, "Concurrent Model", "DEVICE", "CONCURRENCY");
            return Status.Code.OK;
        } catch (StatusRuntimeException exception) {
            return exception.getStatus().getCode();
        }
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
    void searchesModelsAndLoadsAllFeaturesUsingTwoSqlStatements() {
        for (int i = 0; i < 100; i++) {
            String modelIdentifier = unique("n-plus-one-model");
            createModel(modelIdentifier, "N+1 Test Model " + i, "DEVICE", "N_PLUS_ONE");
            featureClient.createSmartFeature(CreateSmartFeatureRequest.newBuilder()
                    .setIdentifier(unique("n-plus-one-feature"))
                    .setSmartModelIdentifier(modelIdentifier)
                    .setName("N+1 Test Feature " + i)
                    .setType("QUERY")
                    .setCategory("N_PLUS_ONE")
                    .build());
        }

        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();

        // Reproduce the previous implementation: one model query plus one feature query per model.
        statistics.clear();
        List<SmartModelEntity> previousModels = modelRepository.search(
                null, null, null, "N_PLUS_ONE", 0, 100);
        previousModels.forEach(model ->
                featureRepository.listByModelIdentifier(model.getIdentifier()));
        long previousNPlusOneStatementCount = statistics.getPrepareStatementCount();

        // Measure the optimized first page independently.
        statistics.clear();
        SearchSmartModelsResponse response = modelClient.searchSmartModels(
                SearchSmartModelsRequest.newBuilder()
                        .setCategory("N_PLUS_ONE")
                        .setPageSize(100)
                        .build());
        long actualSqlStatements = statistics.getPrepareStatementCount();

        assertEquals(100, response.getModelsCount());
        assertEquals(101L, previousNPlusOneStatementCount,
                "Previous implementation should execute one model query plus 100 feature queries");
        assertEquals(2L, actualSqlStatements,
                "Optimized search must execute one model query and one batched feature query");
        assertEquals(100, response.getModelsList().stream()
                .mapToInt(model -> model.getFeaturesCount())
                .sum());
        assertTrue(response.getNextPageToken().isBlank());

        System.out.printf(
                "N+1 query verification: models=%d, previous-query-count=%d, optimized-query-count=%d%n",
                response.getModelsCount(),
                previousNPlusOneStatementCount,
                actualSqlStatements);
    }

    @Test
    void returnsEmptyListWhenSearchHasNoMatch() {
        SearchSmartModelsResponse response = modelClient.searchSmartModels(SearchSmartModelsRequest.newBuilder()
                .setIdentifier(unique("does-not-exist"))
                .build());

        assertTrue(response.getModelsList().isEmpty());
        assertTrue(response.getNextPageToken().isBlank());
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
