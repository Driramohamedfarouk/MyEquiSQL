package org.example.uexpr;

import java.util.Collections;
import java.util.List;

/*
This is a trivial predicate, which represents either true or false.
 */
public class UExprTrivialPredicate implements UExpr {
    boolean value;

    public UExprTrivialPredicate(boolean value) {
        this.value = value;
    }

    @Override
    public UExprKind kind() {
        return UExprKind.TRIVIAL_PREDICATE;
    }

    @Override
    public List<UExpr> children() {
        return Collections.emptyList();
    }


    @Override
    public String toString() {
        if (value) {
            return "[true]";
        } else {
            return "[false]";
        }
    }
}
