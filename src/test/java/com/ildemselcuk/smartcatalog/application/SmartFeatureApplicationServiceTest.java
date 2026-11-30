package com.ildemselcuk.smartcatalog.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.ildemselcuk.smartcatalog.domain.SmartFeature;
import com.ildemselcuk.smartcatalog.exception.DuplicateIdentifierException;
import com.ildemselcuk.smartcatalog.exception.RequestValidationException;
import com.ildemselcuk.smartcatalog.exception.ResourceNotFoundException;
import com.ildemselcuk.smartcatalog.persistence.SmartFeatureEntity;
import com.ildemselcuk.smartcatalog.persistence.SmartFeatureRepository;
import com.ildemselcuk.smartcatalog.persistence.SmartModelEntity;
import com.ildemselcuk.smartcatalog.persistence.SmartModelRepository;

@ExtendWith(MockitoExtension.class)
class SmartFeatureApplicationServiceTest {

    @Mock
    SmartFeatureRepository featureRepository;

    @Mock
    SmartModelRepository modelRepository;

    SmartFeatureApplicationService service;

    @BeforeEach
    void setUp() {
        service = new SmartFeatureApplicationService(featureRepository, modelRepository);
    }

    @Test
    void createsAndPersistsSmartFeature() {
        when(modelRepository.findByIdOptional("camera"))
                .thenReturn(Optional.of(model("camera")));
        when(featureRepository.findByIdOptional("snapshot")).thenReturn(Optional.empty());

        SmartFeature result = service.create(
                "snapshot", "camera", "Take Snapshot", "COMMAND", "IMAGE");

        ArgumentCaptor<SmartFeatureEntity> entity = ArgumentCaptor.forClass(SmartFeatureEntity.class);
        verify(featureRepository).persistAndFlush(entity.capture());
        assertEquals("snapshot", entity.getValue().getIdentifier());
        assertEquals("camera", entity.getValue().getSmartModelIdentifier());
        assertEquals("snapshot", result.identifier());
        assertEquals("camera", result.smartModelIdentifier());
    }

    @Test
    void rejectsFeatureForMissingModel() {
        when(modelRepository.findByIdOptional("missing")).thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> service.create(
                        "snapshot", "missing", "Take Snapshot", "COMMAND", "IMAGE"));
    }

    @Test
    void rejectsDuplicateIdentifier() {
        when(modelRepository.findByIdOptional("camera"))
                .thenReturn(Optional.of(model("camera")));
        when(featureRepository.findByIdOptional("snapshot"))
                .thenReturn(Optional.of(feature("snapshot", "camera")));

        assertThrows(
                DuplicateIdentifierException.class,
                () -> service.create(
                        "snapshot", "camera", "Take Snapshot", "COMMAND", "IMAGE"));
    }

    @Test
    void validatesRequiredCreateFields() {
        assertThrows(
                RequestValidationException.class,
                () -> service.create(
                        "snapshot", "camera", "", "COMMAND", "IMAGE"));
    }

    @Test
    void returnsFeatureByIdentifier() {
        when(featureRepository.findByIdOptional("snapshot"))
                .thenReturn(Optional.of(feature("snapshot", "camera")));

        SmartFeature result = service.get("snapshot");

        assertEquals("snapshot", result.identifier());
        assertEquals("camera", result.smartModelIdentifier());
    }

    @Test
    void rejectsMissingFeature() {
        when(featureRepository.findByIdOptional("missing")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.get("missing"));
    }

    @Test
    void searchesAndNormalizesBlankFilters() {
        when(featureRepository.search("camera", null, "Take Snapshot", null, "IMAGE"))
                .thenReturn(List.of(feature("snapshot", "camera")));

        List<SmartFeature> result = service.search(
                "camera", " ", "Take Snapshot", "", "IMAGE");

        verify(featureRepository).search("camera", null, "Take Snapshot", null, "IMAGE");
        assertEquals(List.of("snapshot"),
                result.stream().map(SmartFeature::identifier).toList());
    }

    private static SmartModelEntity model(String identifier) {
        return new SmartModelEntity(identifier, "Camera", "DEVICE", "CAMERA");
    }

    private static SmartFeatureEntity feature(String identifier, String modelIdentifier) {
        return new SmartFeatureEntity(
                identifier,
                modelIdentifier,
                "Take Snapshot",
                "COMMAND",
                "IMAGE");
    }
}