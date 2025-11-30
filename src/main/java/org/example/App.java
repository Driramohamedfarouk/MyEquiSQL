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

import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class App {

    public static void verify(String schemaFile, String sql1, String sql2) {
        try {
            SchemaPlus rootSchema = Frameworks.createRootSchema(true);
            RelDataTypeFactory typeFactory = new SqlTypeFactoryImpl(RelDataTypeSystem.DEFAULT);

            SchemaParser schemaParser = new SchemaParser();
            SchemaContraints schemaConstraints = schemaParser.parse(schemaFile, rootSchema, typeFactory);

//            System.out.println("Null constraints: " + nullConstraints);
            QueryTranslator queryTranslator = new QueryTranslator(rootSchema);
            EquivalenceChecker verifier = new EquivalenceChecker(schemaConstraints);

            System.out.println("SQL 1: " + sql1);
            System.out.println("SQL 2: " + sql2);

            UExpr u1 = queryTranslator.translate(sql1);
            UExpr u2 = queryTranslator.translate(sql2);

            verifier.check(u1, u2);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void main(String[] args) throws Exception {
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

	String content = Files.readString(Path.of("tpch/test_sql.txt"));

        List<String> sqlList = Pattern.compile("\\r?\\n\\s*\\r?\\n")
                .splitAsStream(content)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
         
        for (int i = 0; i < sqlList.size(); i+=2) {
            System.out.println("SQL #" + (i+1) + ":\n" + sqlList.get(i));
            System.out.println("---------------------");
            verify(schemaFile, sqlList.get(i), sqlList.get(i+1));
        }

    }
}
