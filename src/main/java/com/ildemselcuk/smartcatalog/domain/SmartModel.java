package com.ildemselcuk.smartcatalog.domain;

import java.util.List;

public record SmartModel(
        String identifier,
        String name,
        String type,
        String category,
        List<SmartFeature> features) {

    public SmartModel {
        features = List.copyOf(features);
    }
}

