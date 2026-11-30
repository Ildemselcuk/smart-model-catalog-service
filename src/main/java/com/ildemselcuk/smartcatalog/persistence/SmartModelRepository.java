package com.ildemselcuk.smartcatalog.persistence;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jakarta.enterprise.context.ApplicationScoped;

import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import io.quarkus.panache.common.Sort;

@ApplicationScoped
public class SmartModelRepository implements PanacheRepositoryBase<SmartModelEntity, String> {

    public List<SmartModelEntity> search(
            String identifier,
            String name,
            String type,
            String category,
            int offset,
            int limit) {
        List<String> clauses = new ArrayList<>();
        Map<String, Object> parameters = new HashMap<>();

        addFilter(clauses, parameters, "identifier", identifier);
        addFilter(clauses, parameters, "name", name);
        addFilter(clauses, parameters, "type", type);
        addFilter(clauses, parameters, "category", category);

        if (clauses.isEmpty()) {
            return findAll(Sort.by("identifier"))
                    .range(offset, offset + limit - 1)
                    .list();
        }
        return find(String.join(" and ", clauses), Sort.by("identifier"), parameters)
                .range(offset, offset + limit - 1)
                .list();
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
