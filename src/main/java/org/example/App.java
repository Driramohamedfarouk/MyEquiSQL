package org.example;

import org.apache.calcite.rel.type.RelDataTypeFactory;
import org.apache.calcite.rel.type.RelDataTypeSystem;
import org.apache.calcite.schema.SchemaPlus;
import org.apache.calcite.sql.type.SqlTypeFactoryImpl;
import org.apache.calcite.tools.Frameworks;
import org.example.uexpr.UExpr;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class App {

    public static void main(String[] args) {
//        if (args.length < 3) {
//            System.err.println("Usage: java Main <schemaFile> <sqlFile1> <sqlFile2>");
//            System.exit(1);
//        }
//
//        String schemaFile = args[0];
//        String sqlFile1   = args[1];
//        String sqlFile2   = args[2];
//        System.out.println("Schema: " + schemaFile);
//        System.out.println("SQL1  : " + sqlFile1);
//        System.out.println("SQL2  : " + sqlFile2);

        String schemaFile = "tpch/tpch.schema.sql";
        String sqlFile1 = "tpch/q1.sql";
        String sqlFile2 = "tpch/q2.sql";

        try {
            SchemaPlus rootSchema = Frameworks.createRootSchema(true);
            RelDataTypeFactory typeFactory = new SqlTypeFactoryImpl(RelDataTypeSystem.DEFAULT);

            SchemaParser schemaParser = new SchemaParser();
            schemaParser.parse(schemaFile, rootSchema, typeFactory);

            Map<String, Map<String, Boolean>> nullConstraints = schemaParser.getNullabilityConstraints();
            Map<String, List<Set<String>>> uniqueConstraints = schemaParser.getUniqueConstraints();
//            System.out.println("Null constraints: " + nullConstraints);
            SchemaContraints schemaConstraints = new SchemaContraints(nullConstraints, uniqueConstraints);
            QueryTranslator queryTranslator = new QueryTranslator(rootSchema);
            EquivalenceChecker verifier = new EquivalenceChecker(schemaConstraints);

            // String sql1 = Files.readString(Path.of(sqlFile1));
            // String sql2 = Files.readString(Path.of(sqlFile2));

            String sql2 = "select * from orders where o_orderkey IN ( select l_orderkey from lineitem where l_orderkey > 1)";
            String sql1 = "select * from orders where o_orderkey IN ( select l_orderkey from lineitem where l_orderkey > 1)" +
                    " AND o_orderkey IN ( select l_orderkey from lineitem where l_orderkey > 1)";


            System.out.println("SQL 1: " + sql1);
            System.out.println("SQL 2: " + sql2);

            // 4. Run Pipeline
            UExpr u1 = queryTranslator.translate(sql1);
            UExpr u2 = queryTranslator.translate(sql2);

            verifier.check(u1, u2);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}