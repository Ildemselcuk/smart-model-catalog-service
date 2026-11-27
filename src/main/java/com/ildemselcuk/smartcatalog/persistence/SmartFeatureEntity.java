package com.ildemselcuk.smartcatalog.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "smart_features")
public class SmartFeatureEntity {

    @Id
    @Column(name = "identifier", nullable = false, length = 120)
    private String identifier;

    @Column(name = "smart_model_identifier", nullable = false, length = 120)
    private String smartModelIdentifier;

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Column(name = "feature_type", nullable = false, length = 80)
    private String type;

    @Column(name = "category", nullable = false, length = 80)
    private String category;

    protected SmartFeatureEntity() {
    }

    public SmartFeatureEntity(
            String identifier,
            String smartModelIdentifier,
            String name,
            String type,
            String category) {
        this.identifier = identifier;
        this.smartModelIdentifier = smartModelIdentifier;
        this.name = name;
        this.type = type;
        this.category = category;
    }

    public String getIdentifier() {
        return identifier;
    }

    public String getSmartModelIdentifier() {
        return smartModelIdentifier;
    }

    public String getName() {
        return name;
    }

    public String getType() {
        return type;
    }

    public String getCategory() {
        return category;
    }
}

