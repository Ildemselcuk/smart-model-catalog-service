package com.ildemselcuk.smartcatalog.application;

import static com.ildemselcuk.smartcatalog.mapper.CatalogMapper.toDomain;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.ildemselcuk.smartcatalog.domain.SmartFeature;
import com.ildemselcuk.smartcatalog.domain.SmartModel;
import com.ildemselcuk.smartcatalog.exception.DuplicateIdentifierException;
import com.ildemselcuk.smartcatalog.exception.ResourceNotFoundException;
import com.ildemselcuk.smartcatalog.persistence.SmartFeatureRepository;
import com.ildemselcuk.smartcatalog.persistence.SmartModelEntity;
import com.ildemselcuk.smartcatalog.persistence.SmartModelRepository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

@ApplicationScoped
public class SmartModelApplicationService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;

    private final SmartModelRepository modelRepository;
    private final SmartFeatureRepository featureRepository;

    @Inject
    public SmartModelApplicationService(
            SmartModelRepository modelRepository,
            SmartFeatureRepository featureRepository) {
        this.modelRepository = modelRepository;
        this.featureRepository = featureRepository;
    }

    @Transactional
    public SmartModel create(String identifier, String name, String type, String category) {
        CreateOperationSupport.requireIdentifier(identifier, "identifier");
        CreateOperationSupport.requireText(name, "name", 200);
        CreateOperationSupport.requireText(type, "type", 80);
        CreateOperationSupport.requireText(category, "category", 80);

        if (modelRepository.findByIdOptional(identifier).isPresent()) {
            throw new DuplicateIdentifierException("Smart Model", identifier);
        }

        SmartModelEntity entity = new SmartModelEntity(identifier, name, type, category);
        CreateOperationSupport.persistAndFlush(
                () -> modelRepository.persistAndFlush(entity),
                "Smart Model",
                identifier);
        return toDomain(entity, List.of());
    }

    @Transactional
    public SmartModel get(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            throw new com.ildemselcuk.smartcatalog.exception.RequestValidationException(
                    "identifier is required");
        }
        SmartModelEntity entity = modelRepository.findByIdOptional(identifier)
                .orElseThrow(() -> new ResourceNotFoundException("Smart Model", identifier));
        return withFeatures(entity);
    }

    @Transactional
    public List<SmartModel> search(String identifier, String name, String type, String category) {
        return searchPage(identifier, name, type, category, DEFAULT_PAGE_SIZE, "").models();
    }

    @Transactional
    public SmartModelSearchPage searchPage(
            String identifier,
            String name,
            String type,
            String category,
            int requestedPageSize,
            String pageToken) {
        int pageSize = normalizePageSize(requestedPageSize);
        int offset = decodePageToken(pageToken);

        List<SmartModelEntity> page = modelRepository.search(
                emptyToNull(identifier),
                emptyToNull(name),
                emptyToNull(type),
                emptyToNull(category),
                offset,
                pageSize + 1);

        boolean hasNextPage = page.size() > pageSize;
        List<SmartModelEntity> models = hasNextPage
                ? page.subList(0, pageSize)
                : page;

        if (models.isEmpty()) {
            return new SmartModelSearchPage(List.of(), "");
        }

        List<String> modelIdentifiers = models.stream()
                .map(SmartModelEntity::getIdentifier)
                .toList();

        Map<String, List<SmartFeature>> featuresByModelIdentifier = featureRepository
                .listByModelIdentifiers(modelIdentifiers)
                .stream()
                .map(com.ildemselcuk.smartcatalog.mapper.CatalogMapper::toDomain)
                .collect(Collectors.groupingBy(SmartFeature::smartModelIdentifier));

        List<SmartModel> results = models.stream()
                .map(model -> toDomain(
                        model,
                        featuresByModelIdentifier.getOrDefault(model.getIdentifier(), List.of())))
                .toList();

        String nextPageToken = hasNextPage
                ? encodePageToken(offset + pageSize)
                : "";

        return new SmartModelSearchPage(results, nextPageToken);
    }

    private SmartModel withFeatures(SmartModelEntity entity) {
        List<SmartFeature> features = featureRepository.listByModelIdentifier(entity.getIdentifier())
                .stream()
                .map(com.ildemselcuk.smartcatalog.mapper.CatalogMapper::toDomain)
                .toList();
        return toDomain(entity, features);
    }

    private static int normalizePageSize(int requestedPageSize) {
        if (requestedPageSize <= 0) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(requestedPageSize, MAX_PAGE_SIZE);
    }

    private static int decodePageToken(String pageToken) {
        if (pageToken == null || pageToken.isBlank()) {
            return 0;
        }
        try {
            int offset = Integer.parseInt(new String(
                    Base64.getUrlDecoder().decode(pageToken),
                    StandardCharsets.UTF_8));
            if (offset < 0) {
                throw new IllegalArgumentException("Negative offset");
            }
            return offset;
        } catch (IllegalArgumentException exception) {
            throw new com.ildemselcuk.smartcatalog.exception.RequestValidationException(
                    "page_token is invalid");
        }
    }

    private static String encodePageToken(int offset) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(Integer.toString(offset).getBytes(StandardCharsets.UTF_8));
    }

    private static String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
