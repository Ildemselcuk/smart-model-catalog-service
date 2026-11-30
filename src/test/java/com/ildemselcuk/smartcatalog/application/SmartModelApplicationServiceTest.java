package com.ildemselcuk.smartcatalog.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.anyString;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.ildemselcuk.smartcatalog.domain.SmartModel;
import com.ildemselcuk.smartcatalog.exception.DuplicateIdentifierException;
import com.ildemselcuk.smartcatalog.exception.RequestValidationException;
import com.ildemselcuk.smartcatalog.exception.ResourceNotFoundException;
import com.ildemselcuk.smartcatalog.persistence.SmartFeatureEntity;
import com.ildemselcuk.smartcatalog.persistence.SmartFeatureRepository;
import com.ildemselcuk.smartcatalog.persistence.SmartModelEntity;
import com.ildemselcuk.smartcatalog.persistence.SmartModelRepository;

@ExtendWith(MockitoExtension.class)
class SmartModelApplicationServiceTest {

    @Mock
    SmartModelRepository modelRepository;

    @Mock
    SmartFeatureRepository featureRepository;

    SmartModelApplicationService service;

    @BeforeEach
    void setUp() {
        service = new SmartModelApplicationService(modelRepository, featureRepository);
    }

    @Test
    void createsAndPersistsSmartModel() {
        when(modelRepository.findByIdOptional("camera")).thenReturn(Optional.empty());

        SmartModel result = service.create("camera", "Camera", "DEVICE", "CAMERA");

        ArgumentCaptor<SmartModelEntity> entity = ArgumentCaptor.forClass(SmartModelEntity.class);
        verify(modelRepository).persistAndFlush(entity.capture());
        assertEquals("camera", entity.getValue().getIdentifier());
        assertEquals("Camera", entity.getValue().getName());
        assertEquals("DEVICE", entity.getValue().getType());
        assertEquals("CAMERA", entity.getValue().getCategory());
        assertEquals("camera", result.identifier());
        assertEquals(List.of(), result.features());
    }

    @Test
    void rejectsDuplicateIdentifier() {
        when(modelRepository.findByIdOptional("camera"))
                .thenReturn(Optional.of(model("camera")));

        assertThrows(
                DuplicateIdentifierException.class,
                () -> service.create("camera", "Camera", "DEVICE", "CAMERA"));
    }

    @Test
    void validatesRequiredCreateFields() {
        assertThrows(
                RequestValidationException.class,
                () -> service.create(" ", "Camera", "DEVICE", "CAMERA"));
    }

    @Test
    void returnsModelWithItsFeatures() {
        when(modelRepository.findByIdOptional("camera"))
                .thenReturn(Optional.of(model("camera")));
        when(featureRepository.listByModelIdentifier("camera"))
                .thenReturn(List.of(feature("snapshot", "camera")));

        SmartModel result = service.get("camera");

        assertEquals("camera", result.identifier());
        assertEquals(List.of("snapshot"),
                result.features().stream().map(feature -> feature.identifier()).toList());
    }

    @Test
    void rejectsMissingModel() {
        when(modelRepository.findByIdOptional("missing")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.get("missing"));
    }

    @Test
    void searchesAndLoadsFeaturesInOneBatch() {
        when(modelRepository.search(null, "Camera", null, "CAMERA", 0, 21))
                .thenReturn(List.of(model("camera"), model("door")));
        when(featureRepository.listByModelIdentifiers(List.of("camera", "door")))
                .thenReturn(List.of(
                        feature("snapshot", "camera"),
                        feature("unlock", "door")));

        List<SmartModel> result = service.search(" ", "Camera", "", "CAMERA");

        verify(modelRepository).search(null, "Camera", null, "CAMERA", 0, 21);
        verify(featureRepository).listByModelIdentifiers(List.of("camera", "door"));
        verify(featureRepository, never()).listByModelIdentifier(anyString());
        assertEquals(List.of("camera", "door"),
                result.stream().map(SmartModel::identifier).toList());
        assertEquals(List.of("snapshot"),
                result.get(0).features().stream().map(feature -> feature.identifier()).toList());
        assertEquals(List.of("unlock"),
                result.get(1).features().stream().map(feature -> feature.identifier()).toList());
    }

    @Test
    void returnsEmptyResultWithoutQueryingFeaturesWhenNoModelsMatch() {
        when(modelRepository.search("missing", null, null, null, 0, 21)).thenReturn(List.of());

        List<SmartModel> result = service.search("missing", null, null, null);

        assertEquals(List.of(), result);
        verify(featureRepository, never()).listByModelIdentifiers(org.mockito.ArgumentMatchers.anyList());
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