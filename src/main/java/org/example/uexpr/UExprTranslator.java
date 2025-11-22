package org.example.uexpr;

import org.apache.calcite.rel.RelNode;
import org.apache.calcite.rel.core.AggregateCall;
import org.apache.calcite.rel.core.JoinRelType;
import org.apache.calcite.rel.core.TableScan;
import org.apache.calcite.rel.logical.*;
import org.apache.calcite.rel.type.RelDataTypeField;
import org.apache.calcite.rex.RexCall;
import org.apache.calcite.rex.RexInputRef;
import org.apache.calcite.rex.RexNode;
import org.apache.calcite.rex.RexSubQuery;
import org.apache.calcite.sql.SqlKind;

import java.util.*;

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
    TupleExpr defaultTupleExpr = new TupleExpr("t");

    /**
     * Translate a RelNode tree to a U-expression.
     */
    public UExpr translate(RelNode root) {
        return translateNode(root, defaultTupleExpr);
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

    UExpr translateNode(RelNode node, TupleExpr tupleExpr) {
        // Check cache
        if (nodeToExpr.containsKey(node)) {
            return nodeToExpr.get(node);
        }

        UExpr result;
        String relType = node.getRelTypeName();

        switch (relType) {
            case "LogicalTableScan":
                result = translateTableScan((TableScan) node, tupleExpr);
                break;
            case "LogicalFilter":
                result = translateFilter((LogicalFilter) node, tupleExpr);
                break;
            case "LogicalProject":
                result = translateProject((LogicalProject) node, tupleExpr);
                break;
            case "LogicalAggregate":
                // This could be just a distinct statement or an Aggregate statememt
                LogicalAggregate agg = (LogicalAggregate) node;
                System.out.println("Aggregate: " + agg.toString());
                System.out.println("Aggregate: " + agg.getInput().toString());
                List <AggregateCall> calls = agg.getAggCallList();
                if (calls.isEmpty()) {
                    System.out.println("Aggregate: distinct");
                    result = translateDistinct(agg, tupleExpr);
                } else {
                    throw new UnsupportedOperationException("Aggregate with functions not supported yet.");
                }
                break;
            case "LogicalUnion":
                 result = translateUnion((LogicalUnion) node, tupleExpr);
                 break;
            case "LogicalJoin":
                 result = translateJoin((LogicalJoin) node);
                 break;
            default:
                throw new UnsupportedOperationException("Node type not supported: " + relType);
        }

        nodeToExpr.put(node, result);
        return result;
    }

    private UExpr translateJoin(LogicalJoin join) {
        if (join.getJoinType() != JoinRelType.INNER) {
            throw new UnsupportedOperationException("Only support INNER JOIN for now.");
        }
        if (join.getCondition().getKind() != SqlKind.EQUALS) {
            throw new UnsupportedOperationException("Only support EQUIJOIN for now.");
        }
        // Get Two unique tuple names and
        String tuple_left = freshVar();
        String tuple_right = freshVar();
        TupleExpr leftTupleExpr = new TupleExpr(tuple_left);
        TupleExpr rightTupleExpr = new TupleExpr(tuple_right);
        UExpr left = translateNode(join.getLeft(), leftTupleExpr);
        UExpr right = translateNode(join.getRight(), rightTupleExpr);
        // FIXME(mfd) : This is assumes that the JOIN is at the outermost scope.
        UExpr concat = new UExprPredicateConcat("t", tuple_left, tuple_right);
        RexCall join_cond = (RexCall) join.getCondition();
        RexNode left_ref = join_cond.getOperands().get(0);
        RexNode right_ref = join_cond.getOperands().get(1);
        assert left_ref.getKind() == SqlKind.INPUT_REF;
        assert right_ref.getKind() == SqlKind.INPUT_REF;
        RelDataTypeField left_attr = join.getLeft().getRowType().getFieldList().get(((RexInputRef) left_ref).getIndex());
        RelDataTypeField right_attr = join.getRight().getRowType().getFieldList().get(((RexInputRef) left_ref).getIndex());
        UExpr not_null = new UExprNot(new UExprIsNullColPredicate(tuple_left, left_attr.getName()));
        UExpr join_cond_uexpr = new UExprEquiJoinPredicate(tuple_left, left_attr.getName(), tuple_right, right_attr.getName(), join_cond);
        Set<String> bound_vars = new HashSet<>();
        bound_vars.add(tuple_left);
        bound_vars.add(tuple_right);
        UExpr res = new UExprSummation(bound_vars, new UExprProduct(concat, left, right, join_cond_uexpr, not_null));
        System.out.println(res.toString());
        // print join type
        System.exit(0);
        return null;
    }

    /**
     * R(t)
     *
     * Example:
     * LogicalTableScan(table=[[LINEITEM]])
     * -> LINEITEM(t0)
     */
    private UExpr translateTableScan(TableScan scan, TupleExpr tupleExpr) {
        String tableName = scan.getTable().getQualifiedName().get(
                scan.getTable().getQualifiedName().size() - 1);
        // We don't need to create a fresh variable.
        // We just need a single variable for the whole Uexpr.
        // String var = freshVar();
        // nodeToVar.put(scan, var);

        return new UExprTable(tableName, tupleExpr);
    }

    /**
     * child x [predicate]
     *
     * Example:
     * LogicalFilter(condition=[>($0, 10)])
     * LogicalTableScan(table=[[LINEITEM]])
     * -> LINEITEM(t0) x [t0.l_quantity > 10]
     */
    // TODO(mfd) : Transform this into a RexVisitor that will translate the filter condition into a UExprPredicate.
    //  we need this because we may have Predicates that involve Subqueries, for example :
    //  SELECT .... WHERE 5 > (SELECT COUNT(*) FROM ...);
    private UExpr translateFilter(LogicalFilter filter, TupleExpr tupleExpr) {
        // child first
        // The input of the filter is on which set of tables we're going to apply the filter.
        System.out.println(filter.getInput());
        System.out.println(filter.getInput().getRelTypeName());
        UExpr child = translateNode(filter.getInput(), tupleExpr);
        String childVar = nodeToVar.get(filter.getInput());
        System.out.println("childVar: " + childVar);

        nodeToVar.put(filter, childVar);

        System.out.println("Filter: " + filter.toString());
//        filter.getInputs();
        for (RelNode input : filter.getInputs()) {
            System.out.println("Filter input: " + input.toString());
        }

        RexNode condition = filter.getCondition();
        UExpr res = condition.accept(new Filter2UexprRexVisitor(this, filter, true));
        System.out.println("Filter res: " + res.toString());
        return new UExprProduct(child, res);
        /*
        System.exit(0);
        System.out.println("Condition: " + condition.toString());
        if (condition.getKind() == SqlKind.EXISTS) {
            // child x || subquery ||
            assert condition instanceof RexSubQuery;
            RexSubQuery subquery = (RexSubQuery) condition;
            // TODO(mfd) : since the subquery expression does not matter, and we only
            //  care about whether the subquery is empty or not, we can simplify the
            //  subquery transformation by considering that it is a
            //   SELECT * FROM ;
            //  Let's assume for now that the internal subquery is not an aggregation.
            UExpr subqueryExpr = new UExprDistinct(translateNode(subquery.rel, tupleExpr));
            return new UExprProduct(child, subqueryExpr);
        }
        if (condition.getKind() == SqlKind.IN) {
            // child x || subquery || x not([IsNull(a(t))])
            assert condition instanceof RexCall;
            assert condition instanceof RexSubQuery;
            RexCall call = (RexCall) condition;
            assert call.getOperands().size() == 1;
            RexNode lhs = call.getOperands().get(0);
            assert lhs instanceof RexInputRef;
            RexInputRef ref = (RexInputRef) lhs;
            int index = ref.getIndex();

            RelDataTypeField field = filter.getInput().getRowType().getFieldList().get(index);
            String fieldName = field.getName();
            System.out.println("Field name: " + fieldName);
            // Start by first creating the IsNull(a(t)) predicate.
            // The tuple name should be that of outer scope
            UExprIsNullColPredicate isnull = new UExprIsNullColPredicate("t", fieldName);


            RexSubQuery subquery = (RexSubQuery) condition;
            System.out.println("Subquery: " + subquery.rel.toString());
            // The tuple invloved in the subquery is a column reference
            System.out.println("Subquery tuple: " + subquery.rel.getRowType().getFieldNames().get(0));
            System.out.println("Subquery OP " + subquery.op);
            System.out.println("Subquery operands " + ((RexSubQuery) condition).operands.size());
            // XXX(mfd) : Assume only one level of subqueries for now.
            assert tupleExpr.isRawTuple;
            assert tupleExpr.tupleName.equals("t"); // HACKY
            TupleExpr subqueryTuple = new TupleExpr("t", fieldName);
            UExpr subqueryExpr = new UExprDistinct(translateNode(subquery.rel, subqueryTuple));

            return new UExprProduct(child, subqueryExpr, isnull);
        }

        // This is the case of a simple predicate.
        String predicateStr = simplifyPredicate(condition, childVar);
        UExprPredicate predicate = new UExprPredicate(predicateStr, filter);

        // Build: child x [predicate]
        return new UExprProduct(child, predicate);
         */
    }

    /**
     * Translate LogicalProject. only if it's an identity projection for now
     * SELECT * -> return child
     * 
     * Note: Calcite always adds a LogicalProject on top even for SELECT *
     * We handle that case by checking if it's just selecting all columns in order.
     */
    private UExpr translateProject(LogicalProject project, TupleExpr tupleExpr) {
        boolean isIdentity = isIdentityProjection(project);

        if (!isIdentity) {
            System.out.println("Project: " + project.toString());
            // XXX(mfd) : We can support multi column projections by defining a function for each
            //  collectioon of columns.
            assert project.getProjects().size() == 1;
            String tupleVar = freshVar();
            UExpr input = translateNode(project.getInput(), new TupleExpr(tupleVar));
            // What about we define a Tuple sort for each output schema
            // Create a fuction that projects the columns in order.
            // Here we need a fresh variable name.
            UExpr pred = new UExprRawPredicate(tupleVar, project.getRowType().getFieldNames().get(0), tupleExpr);
            input = new UExprProduct(input, pred);
            UExpr child = new UExprSummation(tupleVar, input);
            return child;
        } else {
            UExpr input = translateNode(project.getInput(), tupleExpr);
            String childVar = nodeToVar.get(project.getInput());
            return input;
        }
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

    public UExpr translateDistinct(LogicalAggregate distinct, TupleExpr tupleExpr) {
        RelNode child = distinct.getInput();
        System.out.println("Child: " + child.toString());
        UExpr childExpr = translateNode(child,  tupleExpr);
        System.out.println("Child expr: " + childExpr.toString());
        String childVar = nodeToVar.get(child);
        System.out.println("Child var: " + childVar);
        UExprDistinct uExprDistinct = new UExprDistinct(childExpr);
        System.out.println("Distinct: " + uExprDistinct.toString());
        return uExprDistinct;
    }

    public UExpr translateUnion(LogicalUnion union, TupleExpr tupleExpr) {
        RelNode child1 = union.getInputs().get(0);
        RelNode child2 = union.getInputs().get(1);
        UExpr child1Expr = translateNode(child1, tupleExpr);
        UExpr child2Expr = translateNode(child2, tupleExpr);
        UExpr uexpr = new UExprAdd(child1Expr, child2Expr);
        // XXX(mfd): For now Q1 UNION Q2 is the same as DISTINCT( Q1 UNION ALL Q2).
        //  is there a simpler way to duplicate free UNION ???
        if (!union.all) {
            uexpr = new UExprDistinct(uexpr);
        }
        return uexpr;
    }

    public void reset() {
        varCounter = 0;
        nodeToExpr.clear();
        nodeToVar.clear();
    }
}