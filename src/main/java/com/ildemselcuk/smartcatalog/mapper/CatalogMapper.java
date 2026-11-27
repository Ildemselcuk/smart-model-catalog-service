package com.ildemselcuk.smartcatalog.mapper;

import java.util.List;

import com.ildemselcuk.smartcatalog.domain.SmartFeature;
import com.ildemselcuk.smartcatalog.domain.SmartModel;
import com.ildemselcuk.smartcatalog.grpc.SmartFeatureMessage;
import com.ildemselcuk.smartcatalog.grpc.SmartModelMessage;
import com.ildemselcuk.smartcatalog.persistence.SmartFeatureEntity;
import com.ildemselcuk.smartcatalog.persistence.SmartModelEntity;

public final class CatalogMapper {

    private CatalogMapper() {
    }

    public static SmartFeature toDomain(SmartFeatureEntity entity) {
        return new SmartFeature(
                entity.getIdentifier(),
                entity.getSmartModelIdentifier(),
                entity.getName(),
                entity.getType(),
                entity.getCategory());
    }

    public static SmartModel toDomain(SmartModelEntity entity, List<SmartFeature> features) {
        return new SmartModel(
                entity.getIdentifier(),
                entity.getName(),
                entity.getType(),
                entity.getCategory(),
                features);
    }

    public static SmartFeatureMessage toMessage(SmartFeature feature) {
        return SmartFeatureMessage.newBuilder()
                .setIdentifier(feature.identifier())
                .setSmartModelIdentifier(feature.smartModelIdentifier())
                .setName(feature.name())
                .setType(feature.type())
                .setCategory(feature.category())
                .build();
    }

    public static SmartModelMessage toMessage(SmartModel model) {
        return SmartModelMessage.newBuilder()
                .setIdentifier(model.identifier())
                .setName(model.name())
                .setType(model.type())
                .setCategory(model.category())
                .addAllFeatures(model.features().stream().map(CatalogMapper::toMessage).toList())
                .build();
    }
}

