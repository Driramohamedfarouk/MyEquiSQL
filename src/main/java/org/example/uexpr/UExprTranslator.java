package org.example.uexpr;

import org.apache.calcite.rel.RelNode;
import org.apache.calcite.rel.core.TableScan;
import org.apache.calcite.rel.logical.LogicalFilter;
import org.apache.calcite.rel.logical.LogicalProject;
import org.apache.calcite.rex.RexNode;

import java.util.HashMap;
import java.util.Map;

/**
 * Translates Calcite RelNode trees to U-expressions.
 *
 * Supported operators:
 * - TableScan -> UExprTable: R(t)
 * - Filter -> UExprProduct: child × [predicate]
 * - Project (identity only) -> pass through to child (no U-expression change)
 */
public class UExprTranslator {
    private int varCounter = 0;
    private final Map<RelNode, UExpr> nodeToExpr = new HashMap<>();
    private final Map<RelNode, String> nodeToVar = new HashMap<>();

    /**
     * Translate a RelNode tree to a U-expression.
     */
    public UExpr translate(RelNode root) {
        return translateNode(root);
    }

    /**
     * Get the tuple variable associated with a RelNode.
     */
    public String getOutputVar(RelNode node) {
        return nodeToVar.get(node);
    }

    private String freshVar() {
        // We just use t0, t1, t2... variable names
        return "t" + (varCounter++);
    }

    private UExpr translateNode(RelNode node) {
        // Check cache
        if (nodeToExpr.containsKey(node)) {
            return nodeToExpr.get(node);
        }

        UExpr result;
        String relType = node.getRelTypeName();

        switch (relType) {
            case "LogicalTableScan":
                result = translateTableScan((TableScan) node);
                break;
            case "LogicalFilter":
                result = translateFilter((LogicalFilter) node);
                break;
            case "LogicalProject":
                result = translateProject((LogicalProject) node);
                break;
            default:
                throw new UnsupportedOperationException("Node type not supported: " + relType);
        }

        nodeToExpr.put(node, result);
        return result;
    }

    /**
     * R(t)
     *
     * Example:
     * LogicalTableScan(table=[[LINEITEM]])
     * -> LINEITEM(t0)
     */
    private UExpr translateTableScan(TableScan scan) {
        String tableName = scan.getTable().getQualifiedName().get(
                scan.getTable().getQualifiedName().size() - 1);
        String var = freshVar();
        nodeToVar.put(scan, var);

        return new UExprTable(tableName, var);
    }

    /**
     * child x [predicate]
     *
     * Example:
     * LogicalFilter(condition=[>($0, 10)])
     * LogicalTableScan(table=[[LINEITEM]])
     * -> LINEITEM(t0) x [t0.l_quantity > 10]
     */
    private UExpr translateFilter(LogicalFilter filter) {
        // child first
        // The input of the filter is on which set of tables we're going to apply the filter.
        System.out.println(filter.getInput());
        System.out.println(filter.getInput().getRelTypeName());
        UExpr child = translateNode(filter.getInput());
        String childVar = nodeToVar.get(filter.getInput());
        System.out.println("childVar: " + childVar);

        nodeToVar.put(filter, childVar);

        RexNode condition = filter.getCondition();
        String predicateStr = simplifyPredicate(condition, childVar);
        UExprPredicate predicate = new UExprPredicate(predicateStr, filter);

        // Build: child x [predicate]
        return new UExprProduct(child, predicate);
    }

    /**
     * Translate LogicalProject. only if it's an identity projection for now
     * SELECT * -> return child
     * 
     * Note: Calcite always adds a LogicalProject on top even for SELECT *
     * We handle that case by checking if it's just selecting all columns in order.
     */
    private UExpr translateProject(LogicalProject project) {
        boolean isIdentity = isIdentityProjection(project);

        if (!isIdentity) {
            throw new UnsupportedOperationException("Only identity projections are supported currently.");
        }

        // just pass through to child
        UExpr child = translateNode(project.getInput());
        String childVar = nodeToVar.get(project.getInput());
        nodeToVar.put(project, childVar);
        return child;
    }

    /**
     * This is true if it projects all input columns in order: $0, $1, $2, ...
     */
    private boolean isIdentityProjection(LogicalProject project) {
        int inputFieldCount = project.getInput().getRowType().getFieldCount();
        int projectFieldCount = project.getRowType().getFieldCount();

        if (inputFieldCount != projectFieldCount) {
            return false;
        }

        // Check if each projection is just $i
        for (int i = 0; i < projectFieldCount; i++) {
            RexNode proj = project.getProjects().get(i);
            // is it an input reference to column i?
            if (!(proj instanceof org.apache.calcite.rex.RexInputRef)) {
                return false;
            }
            org.apache.calcite.rex.RexInputRef ref = (org.apache.calcite.rex.RexInputRef) proj;
            if (ref.getIndex() != i) {
                return false;
            }
        }

        return true;
    }

    /**
     * simplify a RexNode predicate to a string representation
     */
    private String simplifyPredicate(RexNode predicate, String tupleVar) {
        String str = predicate.toString();

        // simple substitutions to make it more readable
        // replace $0, $1, etc. with field references
        // we should probably track schema info
        // TODO(mfd) : probably change this to attribute names for easier debugging.
        str = str.replaceAll("\\$0", tupleVar + ".field0");
        str = str.replaceAll("\\$1", tupleVar + ".field1");
        str = str.replaceAll("\\$2", tupleVar + ".field2");
        str = str.replaceAll("\\$3", tupleVar + ".field3");

        return str;
    }

    public void reset() {
        varCounter = 0;
        nodeToExpr.clear();
        nodeToVar.clear();
    }
}