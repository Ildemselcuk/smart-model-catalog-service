package com.ildemselcuk.smartcatalog.persistence;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jakarta.enterprise.context.ApplicationScoped;

import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import io.quarkus.panache.common.Sort;

@ApplicationScoped
public class SmartFeatureRepository implements PanacheRepositoryBase<SmartFeatureEntity, String> {

    public List<SmartFeatureEntity> listByModelIdentifier(String smartModelIdentifier) {
        return list("smartModelIdentifier", Sort.by("identifier"), smartModelIdentifier);
    }

    public List<SmartFeatureEntity> listByModelIdentifiers(List<String> smartModelIdentifiers) {
        if (smartModelIdentifiers.isEmpty()) {
            return List.of();
        }
        return find("smartModelIdentifier in ?1", Sort.by("identifier"), smartModelIdentifiers).list();
    }

    public List<SmartFeatureEntity> search(
            String smartModelIdentifier,
            String identifier,
            String name,
            String type,
            String category) {
        List<String> clauses = new ArrayList<>();
        Map<String, Object> parameters = new HashMap<>();

        addFilter(clauses, parameters, "smartModelIdentifier", smartModelIdentifier);
        addFilter(clauses, parameters, "identifier", identifier);
        addFilter(clauses, parameters, "name", name);
        addFilter(clauses, parameters, "type", type);
        addFilter(clauses, parameters, "category", category);

        if (clauses.isEmpty()) {
            return listAll(Sort.by("identifier"));
        }
        return find(String.join(" and ", clauses), Sort.by("identifier"), parameters).list();
    }

    private static void addFilter(
            List<String> clauses,
            Map<String, Object> parameters,
            String field,
            String value) {
        if (value != null) {
            clauses.add(field + " = :" + field);
            parameters.put(field, value);
        }
    }
}
