package org.example.uexpr;

import java.util.Collections;
import java.util.List;

// TODO(mfd) : Change the name of this class to UExprRawEqualityPredicate.
public class UExprRawPredicate implements UExpr {
    public String predicate;
    public String tupleName;
    public String attributeName;
    public TupleExpr tupleExpr;
    // [tupleName = attribute(t)]
    public UExprRawPredicate(String tupleName, String attributeName, TupleExpr tupleExpr) {
        this.tupleName = tupleName;
        this.attributeName = attributeName + "_t";
        this.tupleExpr = tupleExpr;
        this.predicate =  tupleExpr + " = " + this.attributeName + "(" + tupleName +")";
        System.out.println("Predicate: " + predicate);
    }

    @Override
    public UExprKind kind() {
        return UExprKind.RAW_PREDICATE;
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
