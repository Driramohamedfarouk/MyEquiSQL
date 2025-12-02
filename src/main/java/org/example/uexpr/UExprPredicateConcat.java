package org.example.uexpr;

import java.util.List;

public class UExprPredicateConcat implements UExpr {

    String concatenated_tuple;
    String t0;
    String t1;
    String predicate;

    UExprPredicateConcat(String concatenated_tuple, String t0, String t1) {
        this.t0 = t0;
        this.t1 = t1;
        this.concatenated_tuple = concatenated_tuple;
        this.predicate = concatenated_tuple + " = concat(" + t0 + "," + t1 + ")";
    }


    @Override
    public UExprKind kind() {
        return UExprKind.CONCAT_PREDICATE;
    }

    @Override
    public List<UExpr> children() {
        return List.of();
    }

    @Override
    public String toString() {
        return "[" + predicate + "]";
    }
}
