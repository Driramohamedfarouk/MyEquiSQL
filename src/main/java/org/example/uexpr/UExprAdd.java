package org.example.uexpr;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public class UExprAdd implements UExpr {
    private final List<UExpr> terms;

    public UExprAdd(List<UExpr> terms) {
        this.terms = new ArrayList<>(terms);
    }

    public UExprAdd(UExpr... terms) {
        this.terms = Arrays.asList(terms);
    }

    public List<UExpr> getTerms() {
        return new ArrayList<>(terms);
    }

    @Override
    public UExprKind kind() {
        return UExprKind.ADD;
    }

    @Override
    public List<UExpr> children() {
        return new ArrayList<>(terms);
    }

    @Override
    public String toString() {
        if (terms.isEmpty()) {
            return "0";
        }
        return terms.stream()
                .map(UExpr::toString)
                .collect(Collectors.joining(" + "));
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj)
            return true;
        if (!(obj instanceof UExprAdd))
            return false;
        UExprAdd other = (UExprAdd) obj;
        return terms.equals(other.terms);
    }
}