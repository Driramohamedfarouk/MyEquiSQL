package org.example;

import org.apache.calcite.plan.RelOptUtil;
import org.apache.calcite.rel.RelNode;
import org.apache.calcite.schema.SchemaPlus;
import org.apache.calcite.sql.SqlNode;
import org.apache.calcite.sql.parser.SqlParseException;
import org.apache.calcite.tools.*;
import org.example.uexpr.UExpr;
import org.example.uexpr.UExprTranslator;

public class QueryTranslator {
    private final Planner planner;

    public QueryTranslator(SchemaPlus rootSchema) {
        FrameworkConfig config = Frameworks.newConfigBuilder()
                .defaultSchema(rootSchema)
                .build();
        this.planner = Frameworks.getPlanner(config);
    }

    public UExpr translate(String sql) {
        try {
            SqlNode parsedQuery = planner.parse(sql);
            System.out.println("Parsed SQL : \n" + parsedQuery.toString());


            SqlNode validatedSQL = planner.validate(parsedQuery);
            RelNode relTree = planner.rel(validatedSQL).rel;
            System.out.println("Rel tree:\n" + RelOptUtil.toString(relTree));

            UExprTranslator translator = new UExprTranslator();
            UExpr uexpr = translator.translate(relTree);
            System.out.println("UExpr:\n" + uexpr.toString());

            planner.close();
            planner.reset();
            return uexpr;
        } catch (SqlParseException | ValidationException | RelConversionException e) {
            throw new RuntimeException("Failed to translate SQL: " + sql, e);
        }
    }
}