package org.example.uexpr;

import org.apache.calcite.rel.logical.LogicalFilter;

import java.util.Collections;
import java.util.List;

public class UExprPredicate implements UExpr {
    // storing the predicate as a string for now. Is this sufficient?
    private final String predicate;
    public final LogicalFilter filter;

    public UExprPredicate(String predicate, LogicalFilter filter) {
        this.predicate = predicate;
        this.filter = filter;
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