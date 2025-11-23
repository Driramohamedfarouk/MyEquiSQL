package org.example;

import org.apache.calcite.config.Lex;
import org.apache.calcite.rel.type.RelDataType;
import org.apache.calcite.rel.type.RelDataTypeFactory;
import org.apache.calcite.schema.SchemaPlus;
import org.apache.calcite.schema.Table;
import org.apache.calcite.schema.impl.AbstractTable;
import org.apache.calcite.sql.SqlDataTypeSpec;
import org.apache.calcite.sql.SqlNode;
import org.apache.calcite.sql.SqlNodeList;
import org.apache.calcite.sql.ddl.SqlColumnDeclaration;
import org.apache.calcite.sql.ddl.SqlCreateTable;
import org.apache.calcite.sql.parser.SqlParseException;
import org.apache.calcite.sql.parser.SqlParser;
import org.apache.calcite.sql.parser.ddl.SqlDdlParserImpl;
import org.apache.calcite.sql.type.SqlTypeName;
import org.apache.calcite.sql.validate.SqlConformanceEnum;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SchemaParser {

    // TableName -> (ColumnName -> IsNullable)
    private final Map<String, Map<String, Boolean>> nullabilityConstraints = new HashMap<>();
    private final Map<String, List<Set<String>>> uniqueConstraints = new HashMap<>();
    public final Map<String, List<ForeignKeyInfo>> foreignKeys = new HashMap<>();

    public SchemaContraints parse(String schemaPath, SchemaPlus rootSchema, RelDataTypeFactory typeFactory) {
        String ddl;
        try {
            ddl = Files.readString(Paths.get(schemaPath), StandardCharsets.UTF_8);
        } catch (IOException e) {
            e.printStackTrace();
            return null;
        }

        String[] ddl_statements = ddl.split(";");

        SqlParser.Config ddl_config = SqlParser.config()
                .withParserFactory(SqlDdlParserImpl.FACTORY)
                .withConformance(SqlConformanceEnum.MYSQL_5)
                .withLex(Lex.MYSQL);

        for (String statement : ddl_statements) {
            String rawStmt = statement.trim();
            if (rawStmt.isEmpty()) continue;

            String tableName = extractTableName(rawStmt);
            if (tableName != null) {
                rawStmt = extractAndRemoveForeignKeys(tableName, rawStmt);
            }

            SqlParser ddl_parser = SqlParser.create(rawStmt, ddl_config);
            SqlNode sqlNode;
            try {
                sqlNode = ddl_parser.parseStmt();
            } catch (SqlParseException e) {
                throw new RuntimeException("Error parsing schema: " + e.getMessage(), e);
            }

            if (sqlNode instanceof SqlCreateTable) {
                handleCreateTable((SqlCreateTable) sqlNode, rootSchema, typeFactory);
            }
        }
        return new SchemaContraints(nullabilityConstraints, uniqueConstraints, foreignKeys);
    }

    private String extractTableName(String stmt) {
        Pattern p = Pattern.compile("CREATE\\s+TABLE\\s+`?([a-zA-Z0-9_]+)`?", Pattern.CASE_INSENSITIVE);
        Matcher m = p.matcher(stmt);
        if (m.find()) {
            return m.group(1).toUpperCase();
        }
        return null;
    }

    private String extractAndRemoveForeignKeys(String tableName, String stmt) {
        foreignKeys.putIfAbsent(tableName, new ArrayList<>());

        Pattern fkPattern = Pattern.compile(
                "FOREIGN\\s+KEY\\s*\\(([^)]+)\\)\\s*REFERENCES\\s*`?([a-zA-Z0-9_]+)`?\\s*\\(([^)]+)\\)(?:[^,)]*)?",
                Pattern.CASE_INSENSITIVE
        );

        Matcher m = fkPattern.matcher(stmt);
        while (m.find()) {
            String sourceColsRaw = m.group(1);
            String targetTable = m.group(2).toUpperCase();
            String targetColsRaw = m.group(3);
            String[] sources = sourceColsRaw.split(",");
            String[] targets = targetColsRaw.split(",");
            if (sources.length == targets.length) {
                for (int i = 0; i < sources.length; i++) {
                    String myCol = sources[i].trim().replaceAll("`", "").toUpperCase();
                    String targetCol = targets[i].trim().replaceAll("`", "").toUpperCase();

                    foreignKeys.get(tableName).add(new ForeignKeyInfo(myCol, targetTable, targetCol));
                    System.out.println("Extracted FK: " + tableName + "." + myCol + " -> " + targetTable + "." + targetCol);
                }
            } else {
                System.err.println("Warning: FK column count mismatch for table " + tableName);
            }
        }
        String cleanedStmt = m.replaceAll("");
        cleanedStmt = cleanedStmt.replaceAll(",(?:\\s*,)+", ",");
        cleanedStmt = cleanedStmt.replaceAll(",\\s*\\)", ")");
        return cleanedStmt;
    }

    private void handleCreateTable(SqlCreateTable createTable, SchemaPlus rootSchema, RelDataTypeFactory typeFactory) {
        String tableName = createTable.name.getSimple().toUpperCase();
        SqlNodeList columnList = createTable.columnList;
        RelDataTypeFactory.Builder builder = typeFactory.builder();

        nullabilityConstraints.put(tableName, new HashMap<>());
        uniqueConstraints.put(tableName, new ArrayList<>());

        for (SqlNode column : columnList) {
            if (column instanceof SqlColumnDeclaration) {
                SqlColumnDeclaration colDecl = (SqlColumnDeclaration) column;
                String columnName = colDecl.name.getSimple().toUpperCase();
                SqlDataTypeSpec typeSpec = colDecl.dataType;
                boolean isNullable = colDecl.strategy != org.apache.calcite.schema.ColumnStrategy.NOT_NULLABLE;
                nullabilityConstraints.get(tableName).put(columnName, isNullable);
                String typeName = typeSpec.getTypeName().getSimple().toLowerCase();
                addTypeToBuilder(builder, columnName, typeName, typeFactory);
            }
            else if (column instanceof org.apache.calcite.sql.ddl.SqlKeyConstraint) {
                org.apache.calcite.sql.ddl.SqlKeyConstraint constraint = (org.apache.calcite.sql.ddl.SqlKeyConstraint) column;
                org.apache.calcite.sql.SqlKind kind = constraint.getOperator().getKind();

                if (kind == org.apache.calcite.sql.SqlKind.PRIMARY_KEY ||
                        kind == org.apache.calcite.sql.SqlKind.UNIQUE) {
                    SqlNodeList columns = (SqlNodeList) constraint.getOperandList().get(1);
                    Set<String> compositeKey = new HashSet<>();
                    for (SqlNode col : columns) {
                        compositeKey.add(col.toString().toUpperCase());
                    }
                    uniqueConstraints.get(tableName).add(compositeKey);
                    System.out.println("Found Unique Key Group: " + compositeKey);
                }
            }
        }

        RelDataType rowType = builder.build();
        Table table = new AbstractTable() {
            @Override
            public RelDataType getRowType(RelDataTypeFactory typeFactory) {
                return rowType;
            }
        };
        rootSchema.add(tableName, table);
        System.out.println("Table added: " + tableName);
    }

    private void addTypeToBuilder(RelDataTypeFactory.Builder builder, String columnName, String typeName, RelDataTypeFactory typeFactory) {
        switch (typeName) {
            case "integer": builder.add(columnName, typeFactory.createSqlType(SqlTypeName.INTEGER)); break;
            case "char": builder.add(columnName, typeFactory.createSqlType(SqlTypeName.CHAR)); break;
            case "varchar": builder.add(columnName, typeFactory.createSqlType(SqlTypeName.VARCHAR, 255)); break;
            case "double": builder.add(columnName, typeFactory.createSqlType(SqlTypeName.DOUBLE)); break;
            case "timestamp": builder.add(columnName, typeFactory.createSqlType(SqlTypeName.TIMESTAMP)); break;
            case "decimal": builder.add(columnName, typeFactory.createSqlType(SqlTypeName.DECIMAL)); break;
            case "date": builder.add(columnName, typeFactory.createSqlType(SqlTypeName.DATE)); break;
            default: throw new RuntimeException("Unknown type: " + typeName);
        }
    }

    public Map<String, Map<String, Boolean>> getNullabilityConstraints() {
        return nullabilityConstraints;
    }
    public Map<String, List<Set<String>>> getUniqueConstraints() { return uniqueConstraints;}
}
