package org.example.uexpr;

import java.util.Collections;
import java.util.List;

// TODO(mfd) : Change the name of this class to UExprRawEqualityPredicate.
public class UExprRawPredicate implements UExpr {
    public String predicate;
    public String tupleName;
    public String attributeName;
    // [tupleName = attribute(t)]
    public UExprRawPredicate(String tupleName, String attributeName) {
        this.tupleName = tupleName;
        this.attributeName = attributeName;
        this.predicate = "t = " + attributeName + "(" + tupleName +")";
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
