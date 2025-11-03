package org.example.uexpr;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Σ{x,y,...}(body)
 */
public class UExprSummation implements UExpr {
    private final Set<String> boundVars;
    private final UExpr body;

    public UExprSummation(Set<String> boundVars, UExpr body) {
        this.boundVars = new HashSet<>(boundVars);
        this.body = body;
    }

    public UExprSummation(String var, UExpr body) {
        this.boundVars = new HashSet<>();
        this.boundVars.add(var);
        this.body = body;
    }

    public Set<String> getBoundVars() {
        return new HashSet<>(boundVars);
    }

    public UExpr getBody() {
        return body;
    }

    @Override
    public UExprKind kind() {
        return UExprKind.SUMMATION;
    }

    @Override
    public List<UExpr> children() {
        return Collections.singletonList(body);
    }

    @Override
    public String toString() {
        String vars = String.join(",", boundVars);
        return "Σ{" + vars + "}(" + body + ")";
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj)
            return true;
        if (!(obj instanceof UExprSummation))
            return false;
        UExprSummation other = (UExprSummation) obj;
        return boundVars.equals(other.boundVars) && body.equals(other.body);
    }
}