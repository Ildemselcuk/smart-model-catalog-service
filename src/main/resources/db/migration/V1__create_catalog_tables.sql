CREATE TABLE smart_models (
    identifier VARCHAR(120) PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    model_type VARCHAR(80) NOT NULL,
    category VARCHAR(80) NOT NULL
);

CREATE TABLE smart_features (
    identifier VARCHAR(120) PRIMARY KEY,
    smart_model_identifier VARCHAR(120) NOT NULL,
    name VARCHAR(200) NOT NULL,
    feature_type VARCHAR(80) NOT NULL,
    category VARCHAR(80) NOT NULL,
    CONSTRAINT fk_smart_feature_model
        FOREIGN KEY (smart_model_identifier) REFERENCES smart_models(identifier)
);

CREATE INDEX idx_smart_models_search
    ON smart_models(name, model_type, category);

CREATE INDEX idx_smart_features_model
    ON smart_features(smart_model_identifier);

CREATE INDEX idx_smart_features_search
    ON smart_features(name, feature_type, category);

