package org.example.uexpr;

import org.apache.calcite.rel.RelNode;
import org.apache.calcite.rel.logical.LogicalFilter;
import org.apache.calcite.rex.RexCall;

import java.util.Collections;
import java.util.List;

public class UExprPredicate implements UExpr {
    public enum UExprPredicateType {
        DEFAULT,
        // IRREDICABLE means very simple predicate, like "a = 1"
        IRREDUCIBLE // XXX(mfd) : Could not think of a better name.
    }

    public UExprPredicateType type = UExprPredicateType.DEFAULT;
    public TupleExpr tupleExpr;
    private String predicate;
    public LogicalFilter filter;
    public RexCall call = null;

    // TODO(mfd) : Remove the sting.
    public UExprPredicate(String predicate, LogicalFilter filter) {
        this.predicate = predicate;
        this.filter = filter;
    }

    public UExprPredicate(TupleExpr tupleExpr, LogicalFilter filter) {
        this.tupleExpr = tupleExpr;
        this.predicate = tupleExpr.attributeName + "(" + tupleExpr.tupleName + ")";
        this.filter = filter;
    }

    public UExprPredicate(RexCall call, LogicalFilter filter) {
        this.filter = filter;
        this.tupleExpr = null;
        this.call = call;
        this.predicate = call.toString();
        this.type = UExprPredicateType.IRREDUCIBLE;
    }

    public String getPredicate() {
        return predicate;
    }

    @Override
    public UExprKind kind() {
        return UExprKind.PREDICATE;
    }

    @Override
    public List<UExpr> children() {
        return Collections.emptyList();
    }

    @Override
    public String toString() {
        return "[" + predicate + "]";
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj)
            return true;
        if (!(obj instanceof UExprPredicate))
            return false;
        UExprPredicate other = (UExprPredicate) obj;
        return predicate.equals(other.predicate);
    }
}