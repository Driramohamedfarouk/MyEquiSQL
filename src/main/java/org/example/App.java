package org.example;

import com.microsoft.z3.ArithExpr;
import org.apache.calcite.config.Lex;
import org.apache.calcite.plan.RelOptUtil;
import org.apache.calcite.rel.RelNode;
import org.apache.calcite.rel.type.RelDataType;
import org.apache.calcite.rel.type.RelDataTypeFactory;
import org.apache.calcite.rel.type.RelDataTypeSystem;
import org.apache.calcite.schema.SchemaPlus;
import org.apache.calcite.schema.Table;
import org.apache.calcite.schema.impl.AbstractTable;
import org.apache.calcite.sql.*;
import org.apache.calcite.sql.ddl.SqlColumnDeclaration;
import org.apache.calcite.sql.ddl.SqlCreateTable;
import org.apache.calcite.sql.parser.SqlParseException;
import org.apache.calcite.sql.parser.SqlParser;
import org.apache.calcite.sql.parser.ddl.SqlDdlParserImpl;
import org.apache.calcite.sql.type.SqlTypeFactoryImpl;
import org.apache.calcite.sql.type.SqlTypeName;
import org.apache.calcite.sql.validate.SqlConformanceEnum;
import org.apache.calcite.tools.*;
import org.example.uexpr.UExpr;
import org.example.uexpr.UExpr2SMT;
import org.example.uexpr.UExprTranslator;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

public class App
{
    private static SchemaPlus rootSchema;

    public static void main( String[] args )
    {

        // Start with an empty schema and add tables when parsing the schema.
        rootSchema = Frameworks.createRootSchema(true);
        RelDataTypeFactory typeFactory = new SqlTypeFactoryImpl(RelDataTypeSystem.DEFAULT);

        String ddl = "";
        try {
            ddl = Files.readString(Paths.get("tpch.schema.sql"), StandardCharsets.UTF_8);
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

        Planner planner = Frameworks.getPlanner(config);


        // String sql = "select * from ( select * from lineitem where l_quantity = 10 and l_discount > 0)";
        // String sql = "select DISTINCT * from lineitem where l_quantity = 10 and l_discount > 0";
//        String sql = "select * from lineitem where NOT EXISTS (select * from orders where o_orderkey = l_orderkey)";

//         String sql = "select l_orderkey, count(*) from lineitem where l_quantity = 10 and l_discount > 0 GROUP BY l_orderkey";
//        String sql = "select l_orderkey from lineitem where l_quantity = 10 and l_discount > 0";
        String sql = "select * from lineitem where l_quantity = 10 " +
                "UNION ALL " +
                "select * from lineitem where l_quantity = 11";
//        sql = "select * from orders where exists (select * from lineitem where l_orderkey = o_orderkey and l_discount > 0)";
        SqlNode parsedQuery = null;

        try {
            parsedQuery = planner.parse(sql);
            System.out.println("Parsed SQL : \n" + parsedQuery.toString());
            SqlNode validatedSQL = planner.validate(parsedQuery);
            RelNode relTree = planner.rel(validatedSQL).rel;
            System.out.println("Rel tree : \n" + RelOptUtil.toString(relTree));

            UExprTranslator translator = new UExprTranslator();
            UExpr uexpr = translator.translate(relTree);
            System.out.println("UExpr : \n" + uexpr.toString());

            UExpr2SMT uexpr2smt = new UExpr2SMT();
            ArithExpr expr = uexpr2smt.translate(uexpr);

            // TODO(mfd) : Z3 printer is a Prefix Notation, we may look to write
            //  it in normal infix notation. Easy to find ready implementation.
            System.out.println("SMT Expr : \n" + expr.toString());

        } catch (SqlParseException | ValidationException | RelConversionException e) {
            throw new RuntimeException(e);
        }

    }
}
