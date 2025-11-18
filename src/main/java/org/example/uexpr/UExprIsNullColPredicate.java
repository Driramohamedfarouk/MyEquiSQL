package org.example.uexpr;

import java.util.Collections;
import java.util.List;

public class UExprIsNullColPredicate implements UExpr {
    public String predicate;
    public TupleExpr tupleExpr;
    // [IsNull(attribute(t))]
    public UExprIsNullColPredicate(String tupleName, String attributeName) {
        this.tupleExpr = new TupleExpr(tupleName, attributeName);
        this.predicate = "IsNull(" + attributeName + "(" + tupleName +"))";
        System.out.println("Predicate: " + predicate);
    }

    @Override
    public UExprKind kind() {
        return UExprKind.IS_NULL_PREDICATE;
    }

    @Override
    public List<UExpr> children() {
        return Collections.emptyList();
    }


    @Override
    public String toString() {
        return "[ " + predicate + " ]";
    }
}
