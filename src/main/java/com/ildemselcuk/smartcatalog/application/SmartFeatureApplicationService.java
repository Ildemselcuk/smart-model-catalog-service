package com.ildemselcuk.smartcatalog.application;

import static com.ildemselcuk.smartcatalog.mapper.CatalogMapper.toDomain;

import java.util.List;

import com.ildemselcuk.smartcatalog.domain.SmartFeature;
import com.ildemselcuk.smartcatalog.exception.DuplicateIdentifierException;
import com.ildemselcuk.smartcatalog.exception.RequestValidationException;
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
        requireValue(identifier, "identifier");
        requireValue(smartModelIdentifier, "smart_model_identifier");
        requireValue(name, "name");
        requireValue(type, "type");
        requireValue(category, "category");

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
        featureRepository.persist(entity);
        return toDomain(entity);
    }

    @Transactional
    public SmartFeature get(String identifier) {
        requireValue(identifier, "identifier");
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

    private static void requireValue(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new RequestValidationException(field + " is required");
        }
    }

    private static String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}

