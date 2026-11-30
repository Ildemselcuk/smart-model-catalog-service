package com.ildemselcuk.smartcatalog.application;

import static com.ildemselcuk.smartcatalog.mapper.CatalogMapper.toDomain;

import java.util.List;

import com.ildemselcuk.smartcatalog.domain.SmartFeature;
import com.ildemselcuk.smartcatalog.exception.DuplicateIdentifierException;
import com.ildemselcuk.smartcatalog.exception.ResourceNotFoundException;
import com.ildemselcuk.smartcatalog.persistence.SmartFeatureEntity;
import com.ildemselcuk.smartcatalog.persistence.SmartFeatureRepository;
import com.ildemselcuk.smartcatalog.persistence.SmartModelRepository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

@ApplicationScoped
public class SmartFeatureApplicationService {

    private final SmartFeatureRepository featureRepository;
    private final SmartModelRepository modelRepository;

    @Inject
    public SmartFeatureApplicationService(
            SmartFeatureRepository featureRepository,
            SmartModelRepository modelRepository) {
        this.featureRepository = featureRepository;
        this.modelRepository = modelRepository;
    }

    @Transactional
    public SmartFeature create(
            String identifier,
            String smartModelIdentifier,
            String name,
            String type,
            String category) {
        CreateOperationSupport.requireIdentifier(identifier, "identifier");
        CreateOperationSupport.requireIdentifier(smartModelIdentifier, "smart_model_identifier");
        CreateOperationSupport.requireText(name, "name", 200);
        CreateOperationSupport.requireText(type, "type", 80);
        CreateOperationSupport.requireText(category, "category", 80);

        if (modelRepository.findByIdOptional(smartModelIdentifier).isEmpty()) {
            throw new ResourceNotFoundException("Smart Model", smartModelIdentifier);
        }
        if (featureRepository.findByIdOptional(identifier).isPresent()) {
            throw new DuplicateIdentifierException("Smart Feature", identifier);
        }

        SmartFeatureEntity entity = new SmartFeatureEntity(
                identifier,
                smartModelIdentifier,
                name,
                type,
                category);
        CreateOperationSupport.persistAndFlush(
                () -> featureRepository.persistAndFlush(entity),
                "Smart Feature",
                identifier);
        return toDomain(entity);
    }

    @Transactional
    public SmartFeature get(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            throw new com.ildemselcuk.smartcatalog.exception.RequestValidationException(
                    "identifier is required");
        }
        return featureRepository.findByIdOptional(identifier)
                .map(com.ildemselcuk.smartcatalog.mapper.CatalogMapper::toDomain)
                .orElseThrow(() -> new ResourceNotFoundException("Smart Feature", identifier));
    }

    @Transactional
    public List<SmartFeature> search(
            String smartModelIdentifier,
            String identifier,
            String name,
            String type,
            String category) {
        return featureRepository.search(
                        emptyToNull(smartModelIdentifier),
                        emptyToNull(identifier),
                        emptyToNull(name),
                        emptyToNull(type),
                        emptyToNull(category))
                .stream()
                .map(com.ildemselcuk.smartcatalog.mapper.CatalogMapper::toDomain)
                .toList();
    }

    private static String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
