package org.example;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.Set;

import org.apache.calcite.config.Lex;
import org.apache.calcite.plan.RelOptUtil;
import org.apache.calcite.rel.RelNode;
import org.apache.calcite.rel.type.RelDataType;
import org.apache.calcite.rel.type.RelDataTypeFactory;
import org.apache.calcite.rel.type.RelDataTypeSystem;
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
import org.apache.calcite.sql.type.SqlTypeFactoryImpl;
import org.apache.calcite.sql.type.SqlTypeName;
import org.apache.calcite.sql.validate.SqlConformanceEnum;
import org.apache.calcite.tools.FrameworkConfig;
import org.apache.calcite.tools.Frameworks;
import org.apache.calcite.tools.Planner;
import org.apache.calcite.tools.RelConversionException;
import org.apache.calcite.tools.ValidationException;
import org.example.uexpr.UExpr;
import org.example.uexpr.UExpr2SMT;
import org.example.uexpr.UExprKind;
import org.example.uexpr.UExprSummation;
import org.example.uexpr.UExprTranslator;

import com.microsoft.z3.ArithExpr;
import com.microsoft.z3.BoolExpr;
import com.microsoft.z3.Context;
import com.microsoft.z3.Expr;
import com.microsoft.z3.Solver;
import com.microsoft.z3.Status;

public class App
{
    private static SchemaPlus rootSchema;
    private static Planner planner;
    private static Context context;
    private static UExpr2SMT uexpr2smt;

    public static UExpr SQL2UExpr(String sql) {
        SqlNode parsedQuery = null;
        UExpr uexpr = null;
        try {
            parsedQuery = planner.parse(sql);
            System.out.println("Parsed SQL : \n" + parsedQuery.toString());
            SqlNode validatedSQL = planner.validate(parsedQuery);
            RelNode relTree = planner.rel(validatedSQL).rel;
            System.out.println("Rel tree : \n" + RelOptUtil.toString(relTree));

            UExprTranslator translator = new UExprTranslator();
            uexpr = translator.translate(relTree);
            System.out.println("UExpr : \n" + uexpr.toString());

            // Reset the planner
            planner.close();
            planner.reset();

        } catch (SqlParseException | ValidationException | RelConversionException e) {
            throw new RuntimeException(e);
        }
        return uexpr;
    }

    public static void main( String[] args )
    {
        if (args.length < 3) {
            System.err.println("Usage: java Main <schemaFile> <sqlFile1> <sqlFile2>");
            System.exit(1);
        }

        String schemaFile = args[0];
        String sqlFile1   = args[1];
        String sqlFile2   = args[2];
        System.out.println("Schema: " + schemaFile);
        System.out.println("SQL1  : " + sqlFile1);
        System.out.println("SQL2  : " + sqlFile2);

        // // TODO(mfd) : Add a command line argument to specify the SQL files and the schema file.
        // String schemaFile = "tpch/tpch.schema.sql";
        // String sqlFile1 = "tpch/q1.sql";
        // String sqlFile2 = "tpch/q2.sql";

        // Start with an empty schema and add tables when parsing the schema.
        rootSchema = Frameworks.createRootSchema(true);
        RelDataTypeFactory typeFactory = new SqlTypeFactoryImpl(RelDataTypeSystem.DEFAULT);

        String ddl = "";
        try {
            ddl = Files.readString(Paths.get(schemaFile), StandardCharsets.UTF_8);
        } catch (IOException e) {
            e.printStackTrace();
        }

        String[] ddl_statements = ddl.split(";");
        System.out.println(ddl_statements.length);

        SqlParser.Config ddl_config = SqlParser.config()
                .withParserFactory(SqlDdlParserImpl.FACTORY)
                .withConformance(SqlConformanceEnum.MYSQL_5)
                .withLex(Lex.MYSQL);

        SqlParser ddl_parser = null;

        for (String statement : ddl_statements) {
            ddl_parser = SqlParser.create(statement.trim(), ddl_config);
            SqlNode sqlNode = null;
            try {
                sqlNode = ddl_parser.parseStmt();
            } catch (SqlParseException e) {
                throw new RuntimeException(e);
            }
            if (sqlNode instanceof SqlCreateTable createTable) {
//                System.out.println(createTable.name);
                String tableName = createTable.name.getSimple();
                System.out.println(tableName);
                SqlNodeList columnList = createTable.columnList;
                RelDataTypeFactory.Builder builder = typeFactory.builder();
                for (SqlNode column : columnList) {
                    if (!(column instanceof SqlColumnDeclaration)) {
                        System.out.println("Unexpected column type: " + column.getClass().getSimpleName());
                        continue;
                    }
                    SqlColumnDeclaration colDecl = (SqlColumnDeclaration) column;
                    String columnName = colDecl.name.getSimple().toUpperCase();
                    SqlDataTypeSpec typeSpec = colDecl.dataType;
                    String typeName = typeSpec.getTypeName().getSimple().toLowerCase();
                    switch (typeName) {
                        case "integer":
                            builder.add(columnName, typeFactory.createSqlType(SqlTypeName.INTEGER));
                            break;
                        case "char":
                            builder.add(columnName, typeFactory.createSqlType(SqlTypeName.CHAR));
                            break;
                        case "varchar":
                            builder.add(columnName, typeFactory.createSqlType(SqlTypeName.VARCHAR, 255));
                            break;
                        case "double":
                            builder.add(columnName, typeFactory.createSqlType(SqlTypeName.DOUBLE));
                            break;
                        case "timestamp":
                            builder.add(columnName, typeFactory.createSqlType(SqlTypeName.TIMESTAMP));
                            break;
                        case "decimal":
                            builder.add(columnName, typeFactory.createSqlType(SqlTypeName.DECIMAL));
                            break;
                        case "date":
                            builder.add(columnName, typeFactory.createSqlType(SqlTypeName.DATE));
                            break;
                        default:
                            throw new RuntimeException("Unknown type: " + typeName);
                    }
                }
                RelDataType rowType = builder.build();
                // TODO(mfd) : Probably we need our own table implementation.
                Table table = new AbstractTable() {
                    @Override
                    public RelDataType getRowType(RelDataTypeFactory typeFactory) {
                        return rowType;
                    }
                };
                // Finally, add the table to the schema.
                rootSchema.add(tableName.toUpperCase(), table);
                System.out.println("Table added: " + tableName);
            }
        }

        // Config object that tells the planner how to behave
        FrameworkConfig config = Frameworks.newConfigBuilder()
                .defaultSchema(rootSchema)
                .build();

         planner = Frameworks.getPlanner(config);


        String sql1 = null;
        String sql2 = null;
        try {
            sql1 = Files.readString(Path.of(sqlFile1));
            sql2 = Files.readString(Path.of(sqlFile2));
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        System.out.println("sql1:" + sql1);
        System.out.println("sql2:" + sql2);

        context = new Context();
        uexpr2smt = new UExpr2SMT(context);

        // sql1 = "select l_quantity from (select l_quantity from lineitem where l_shipdate < l_commitdate)";
        // sql2 = "select l_quantity from lineitem where l_shipdate < l_commitdate";

        UExpr uexpr1 = SQL2UExpr(sql1);
//        System.out.println("SMT Expr : \n" + expr1.toString());
//        System.exit(0);
        UExpr uexpr2 = SQL2UExpr(sql2);

        // First easy case:
        // The two UExpression do do involve summation
        ArithExpr expr1 = null;
        ArithExpr expr2 = null;

        if (uexpr1.kind() != UExprKind.SUMMATION && uexpr2.kind() != UExprKind.SUMMATION) {
           expr1 = uexpr2smt.translate(uexpr1);
           expr2 = uexpr2smt.translate(uexpr2);
        } else if (uexpr1.kind() == UExprKind.SUMMATION && uexpr2.kind() == UExprKind.SUMMATION) {
            // There is the second easy case in which both summations involve the same number of
            // variables. Although for now we support only a single varible.
            UExprSummation sum1 = (UExprSummation) uexpr1;
            UExprSummation sum2 = (UExprSummation) uexpr2;
            if (sum1.children().size() !=  sum2.children().size()) {
                System.err.println("Cannot handle this case yet.");
                System.exit(0);
            }
            expr1 = uexpr2smt.translate(sum1.children().get(0));
            expr2 = uexpr2smt.translate(sum2.children().get(0));
        } else {
            // I don't know how to handle this case yet.
            System.err.println("Cannot handle this case yet.");
            System.exit(0);
        }

        assert expr1 != null;
        assert expr2 != null;

        // TODO(mfd) : Z3 printer is a Prefix Notation, we may look to write
        //  it in normal infix notation. Easy to find ready implementation.
        System.out.println("SMT Expr : \n" + expr1.toString());
        System.out.println("SMT Expr : \n" + expr2.toString());

        uexpr2smt.rel_funcdecls.forEach((k, v) -> {
            System.out.println(k + " : " + v.toString());
        });


        BoolExpr finalformula = context.mkDistinct(expr1, expr2);

        Z3variableCollector collector = new Z3variableCollector();

        Set<Expr<?>> vars = new HashSet<>();
        collector.collectVariables(finalformula, vars);



        System.out.println("\nVariables involved:");
        for (Expr<?> v : vars) {
            System.out.println("- " + v + " : " + v.getSort());
        }

        System.out.println("\nSMT Formula : \n" + finalformula.toString());

        Solver solver = context.mkSolver();

        solver.add(finalformula);

        Status status = solver.check();

        System.out.println("SMT Result : " + status);

        if (status == Status.SATISFIABLE) {
            System.out.println("The two queries are not equivalent.");
        } else if (status == Status.UNSATISFIABLE) {
            System.out.println("The two queries are equivalent.");
        } else {
            System.out.println("Z3 could not figure out if the two queries are equivalent or not.");
        }
    }
}
