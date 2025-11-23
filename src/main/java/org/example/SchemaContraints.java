package org.example;

import java.util.List;
import java.util.Map;
import java.util.Set;

public class SchemaContraints {
    private final Map<String, Map<String, Boolean>> nullabilityConstraints;
    private final Map<String, List<Set<String>>> uniqueConstraints;
    public final Map<String, List<ForeignKeyInfo>> foreignKeys;

    public SchemaContraints(Map<String, Map<String, Boolean>> nullabilityConstraints,
                            Map<String, List<Set<String>>> uniquenessConstraints, Map<String, List<ForeignKeyInfo>> foreignKeys) {
        this.nullabilityConstraints = nullabilityConstraints;
        this.uniqueConstraints = uniquenessConstraints;
        this.foreignKeys = foreignKeys;
    }
    public Map<String, Map<String, Boolean>> getNullabilityConstraints() {
        return nullabilityConstraints;
    }
    public Map<String, List<Set<String>>> getUniquenessConstraints() {
        return uniqueConstraints;
    }
    public Map<String, List<ForeignKeyInfo>> getForeignKeys() { return foreignKeys;}
}
