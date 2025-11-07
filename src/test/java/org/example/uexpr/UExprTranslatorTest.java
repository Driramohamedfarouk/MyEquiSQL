package org.example.uexpr;

import junit.framework.TestCase;
import org.apache.calcite.plan.RelOptUtil;
import org.apache.calcite.rel.RelNode;
import org.apache.calcite.schema.SchemaPlus;
import org.apache.calcite.sql.SqlNode;
import org.apache.calcite.tools.*;

/**
 * SQL -> Calcite Parse -> Validate -> RelNode -> U-expression
 */
public class UExprTranslatorTest extends TestCase {
    private Planner planner;
    private UExprTranslator translator;

    @Override
    protected void setUp() throws Exception {
        super.setUp();

        // schema using Calcite
        SchemaPlus rootSchema = Frameworks.createRootSchema(true);

        // manual table definitions for now
        rootSchema.add("LINEITEM", new org.apache.calcite.schema.impl.AbstractTable() {
            @Override
            public org.apache.calcite.rel.type.RelDataType getRowType(
                    org.apache.calcite.rel.type.RelDataTypeFactory typeFactory) {
                return typeFactory.builder()
                        .add("l_orderkey", typeFactory.createJavaType(Integer.class))
                        .add("l_quantity", typeFactory.createJavaType(Double.class))
                        .add("l_extendedprice", typeFactory.createJavaType(Double.class))
                        .add("l_discount", typeFactory.createJavaType(Double.class))
                        .build();
            }
        });

        rootSchema.add("ORDERS", new org.apache.calcite.schema.impl.AbstractTable() {
            @Override
            public org.apache.calcite.rel.type.RelDataType getRowType(
                    org.apache.calcite.rel.type.RelDataTypeFactory typeFactory) {
                return typeFactory.builder()
                        .add("o_orderkey", typeFactory.createJavaType(Integer.class))
                        .add("o_custkey", typeFactory.createJavaType(Integer.class))
                        .add("o_totalprice", typeFactory.createJavaType(Double.class))
                        .build();
            }
        });

        FrameworkConfig config = Frameworks.newConfigBuilder()
                .defaultSchema(rootSchema)
                .build();

        planner = Frameworks.getPlanner(config);
        translator = new UExprTranslator();
    }

    @Override
    protected void tearDown() throws Exception {
        if (planner != null) {
            planner.close();
        }
        super.tearDown();
    }

    /**
     * Helper method to translate SQL to U-expression
     */
    private UExpr translateSQL(String sql) throws Exception {
        SqlNode parsed = planner.parse(sql);
        SqlNode validated = planner.validate(parsed);
        RelNode relNode = planner.rel(validated).rel;

        System.out.println("=== SQL ===");
        System.out.println(sql);
        System.out.println("\n=== RelNode ===");
        System.out.println(RelOptUtil.toString(relNode));

        UExpr uexpr = translator.translate(relNode);
        System.out.println("\n=== U-Expression ===");
        System.out.println(uexpr.toString());
        System.out.println();

        translator.reset();
        planner.close();
        setUp();
        return uexpr;
    }

    /**
     * SELECT *
     */
    public void testSimpleTableScan() throws Exception {
        String sql = "SELECT * FROM LINEITEM";
        UExpr uexpr = translateSQL(sql);

        // Should be just the table
        assertEquals(UExprKind.TABLE, uexpr.kind());
        UExprTable table = (UExprTable) uexpr;
        assertEquals("LINEITEM", table.getTableName());
    }

    /**
     * Table scan with filter
     * SQL: SELECT * FROM LINEITEM WHERE l_quantity > 10
     * Expected: LINEITEM(t0) × [t0.field1 > 10]
     */
    public void testFilteredScan() throws Exception {
        String sql = "SELECT * FROM LINEITEM WHERE \"l_quantity\" > 10";
        UExpr uexpr = translateSQL(sql);

        // Should be a product
        assertEquals(UExprKind.MULTIPLY, uexpr.kind());
        UExprProduct prod = (UExprProduct) uexpr;

        // Product should have 2 factors: table and predicate
        assertEquals(2, prod.getFactors().size());
        assertEquals(UExprKind.TABLE, prod.getFactors().get(0).kind());
        assertEquals(UExprKind.PREDICATE, prod.getFactors().get(1).kind());
    }

    /**
     * Multiple filters (AND)
     * SQL: SELECT * FROM LINEITEM WHERE l_quantity > 10 AND l_discount < 0.05
     * Expected: LINEITEM(t0) × [t0.field1 > 10 AND t0.field3 < 0.05]
     */
    public void testMultipleFilters() throws Exception {
        String sql = "SELECT * FROM LINEITEM WHERE \"l_quantity\" > 10 AND \"l_discount\" < 0.05";
        UExpr uexpr = translateSQL(sql);

        // Should be: LINEITEM(t0) × [combined predicate]
        assertEquals(UExprKind.MULTIPLY, uexpr.kind());
        UExprProduct prod = (UExprProduct) uexpr;

        // Should have table and one combined predicate
        assertEquals(2, prod.getFactors().size());
        assertEquals(UExprKind.TABLE, prod.getFactors().get(0).kind());
        assertEquals(UExprKind.PREDICATE, prod.getFactors().get(1).kind());
    }

}
