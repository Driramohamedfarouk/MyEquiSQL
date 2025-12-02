package org.example.uexpr;

import com.microsoft.z3.BoolExpr;
import org.apache.calcite.rel.RelNode;
import org.apache.calcite.rel.logical.LogicalFilter;
import org.apache.calcite.rel.type.RelDataTypeField;
import org.apache.calcite.rel.type.RelDataTypeSystem;
import org.apache.calcite.rex.*;
import org.apache.calcite.sql.SqlKind;

import java.util.List;
import java.util.Objects;

public class Filter2UexprRexVisitor extends RexVisitorImpl<UExpr> {

    UExprTranslator translator;

    LogicalFilter filter;
    
    protected Filter2UexprRexVisitor(UExprTranslator translator, LogicalFilter filter, boolean deep) {
        super(deep);
        this.filter = filter;
        this.translator = translator;
    }

    @Override
    public UExpr visitInputRef(RexInputRef inputRef) {
        System.out.println("visitInputRef: " + inputRef);
        throw new UnsupportedOperationException("visitInputRef not supported yet.");
    }

    @Override
    public UExpr visitLocalRef(RexLocalRef localRef) {
        System.out.println("visitLocalRef: " + localRef);
        throw new UnsupportedOperationException("visitLocalRef not supported yet.");
    }

    @Override
    public UExpr visitLiteral(RexLiteral literal) {
        assert Objects.equals(literal.getType().toString(), "BOOLEAN");
        return new UExprTrivialPredicate((boolean) literal.getValue());
    }

    @Override
    public UExpr visitCall(RexCall call) {
        System.out.println("Visiting call: " + call.getOperator().getName());
        String op = call.getOperator().getName();
        List<RexNode> operands = call.getOperands();

        switch (op) {
            // We can assume for now, for arithmetic Operato
            case "=":
            case "<":
            case ">":
            case "<=":
            case ">=":
                // System.out.println(call.toString());
                // Pass in the Rex Subtree of the Predicate.
                // I need to assert that the operands are simple literals or column references.
                return new UExprPredicate(call, this.filter);
            case "OR":
                return new UExprProduct(operands.stream().map(o -> o.accept(this)).toArray(UExpr[]::new));
            case "NOT":
                // XXX(mfd) : Return the predicate as is, it contains not in the RexNode.
                return operands.get(0).accept(this);
            case "AND":
                return new UExprProduct(operands.stream().map(o -> o.accept(this)).toArray(UExpr[]::new));
            case "IS NULL":
                return isNullHelper(operands.get(0), filter.getInput());
            default:
                throw new UnsupportedOperationException("Unsupported operator: " + op);
        }
    }

    @Override
    public UExpr visitOver(RexOver over) {
        System.out.println("visitOver: " + over);
        throw new UnsupportedOperationException("visitOver not supported yet.");
    }

    @Override
    public UExpr visitCorrelVariable(RexCorrelVariable correlVariable) {
        System.out.println("visitCorrelVariable: " + correlVariable);
        throw new UnsupportedOperationException("visitCorrelVariable not supported yet.");
    }

    @Override
    public UExpr visitDynamicParam(RexDynamicParam dynamicParam) {
        System.out.println("visitDynamicParam: " + dynamicParam);
        throw new UnsupportedOperationException("visitDynamicParam not supported yet.");
    }

    @Override
    public UExpr visitRangeRef(RexRangeRef rangeRef) {
        System.out.println("visitRangeRef: " + rangeRef);
        throw new UnsupportedOperationException("visitRangeRef not supported yet.");
    }

    @Override
    public UExpr visitFieldAccess(RexFieldAccess fieldAccess) {
        System.out.println("visitFieldAccess: " + fieldAccess);
        throw new UnsupportedOperationException("visitFieldAccess not supported yet.");
    }

    @Override
    public UExpr visitSubQuery(RexSubQuery subQuery) {
        System.out.println("visitSubQuery: " + subQuery);
        if (subQuery.getKind() == SqlKind.IN) {
            RexNode lhs = subQuery.getOperands().get(0);
            assert lhs instanceof RexInputRef;
            RexInputRef ref = (RexInputRef) lhs;
            int index = ref.getIndex();

            RelDataTypeField field = filter.getInput().getRowType().getFieldList().get(index);
            String fieldName = field.getName();
            System.out.println("Field name: " + fieldName);
            // Start by first creating the IsNull(a(t)) predicate.
            // The tuple name should be that of outer scope
            UExprIsNullColPredicate isnull = new UExprIsNullColPredicate("t", fieldName);


            // The tuple invloved in the subquery is a column reference
            System.out.println("Subquery tuple: " + subQuery.rel.getRowType().getFieldNames().get(0));
            System.out.println("Subquery OP " + subQuery.op);

            TupleExpr subqueryTuple = new TupleExpr("t", fieldName);

            // XXX(mfd) : I guess this will handle multiple levels of subqueries.
            UExpr subqueryExpr = this.translator.translateNode(subQuery.rel, subqueryTuple);

            // XXX(mfd) : Too ugly, I wish I implemented the builder pattern for UExprs.
            return new UExprProduct(new UExprDistinct(subqueryExpr), new UExprNot(isnull));
        }
        throw new UnsupportedOperationException("visitSubQuery not supported for kind: " + subQuery.getKind());
    }

    @Override
    public UExpr visitTableInputRef(RexTableInputRef fieldRef) {
        System.out.println("visitTableInputRef: " + fieldRef);
        throw new UnsupportedOperationException("visitTableInputRef not supported yet.");
    }

    @Override
    public UExpr visitPatternFieldRef(RexPatternFieldRef fieldRef) {
        System.out.println("visitPatternFieldRef: " + fieldRef);
        throw new UnsupportedOperationException("Not supported yet.");
    }

    @Override
    public void visitList(Iterable<? extends RexNode> exprs, List<UExpr> out) {
        System.out.println("visitList (with out parameter): " + exprs);
        throw new UnsupportedOperationException("Not supported yet.");
        // RexVisitor.super.visitList(exprs, out);
    }

    @Override
    public List<UExpr> visitList(Iterable<? extends RexNode> exprs) {
        System.out.println("visitList: " + exprs);
        throw new UnsupportedOperationException("Not supported yet.");
        // return RexVisitor.super.visitList(exprs);
    }

    @Override
    public void visitEach(Iterable<? extends RexNode> exprs) {
        System.out.println("visitEach: " + exprs);
        throw new UnsupportedOperationException("Not supported yet.");
        // RexVisitor.super.visitEach(exprs);
    }

    private UExpr isNullHelper(RexNode node, RelNode inputRef) {
        // We handle two cases for is null
        if (node instanceof RexInputRef) {
            // cast to RexInputRef
            RexInputRef ref = (RexInputRef) node;
            String colName = inputRef.getRowType().getFieldList().get(ref.getIndex()).getName();
            return new UExprIsNullColPredicate("t", colName);
        }
        if (node instanceof RexLiteral) {
            return new UExprTrivialPredicate(false);
        }
        throw new UnsupportedOperationException("Is Null supports only input ref and literal for now " + node.getType());
    }
}
