package org.example.uexpr;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public class UExprProduct implements UExpr {
    private final List<UExpr> factors;

    public UExprProduct(List<UExpr> factors) {
        this.factors = new ArrayList<>(factors);
    }

    public UExprProduct(UExpr... factors) {
        this.factors = Arrays.asList(factors);
    }

    public List<UExpr> getFactors() {
        return new ArrayList<>(factors);
    }

    @Override
    public UExprKind kind() {
        return UExprKind.MULTIPLY;
    }

    @Override
    public List<UExpr> children() {
        return new ArrayList<>(factors);
    }

    @Override
    public String toString() {
        if (factors.isEmpty()) {
            return "1";
        }
        return factors.stream()
                .map(UExpr::toString)
                .collect(Collectors.joining(" x "));
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj)
            return true;
        if (!(obj instanceof UExprProduct))
            return false;
        UExprProduct other = (UExprProduct) obj;
        return factors.equals(other.factors);
    }
}