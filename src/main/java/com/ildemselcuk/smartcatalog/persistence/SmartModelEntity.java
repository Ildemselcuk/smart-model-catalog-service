package com.ildemselcuk.smartcatalog.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "smart_models")
public class SmartModelEntity {

    @Id
    @Column(name = "identifier", nullable = false, length = 120)
    private String identifier;

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Column(name = "model_type", nullable = false, length = 80)
    private String type;

    @Column(name = "category", nullable = false, length = 80)
    private String category;

    protected SmartModelEntity() {
    }

    public SmartModelEntity(String identifier, String name, String type, String category) {
        this.identifier = identifier;
        this.name = name;
        this.type = type;
        this.category = category;
    }

    public String getIdentifier() {
        return identifier;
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

