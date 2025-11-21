package org.example.uexpr;

import java.util.Collections;
import java.util.List;

/**
 * not(e)
 */
public class UExprNot implements UExpr {
    private final UExpr body;

    public UExprNot(UExpr body) {
        this.body = body;
    }

    public UExpr getBody() {
        return body;
    }

    @Override
    public UExprKind kind() {
        return UExprKind.NOT;
    }

    @Override
    public List<UExpr> children() {
        return Collections.singletonList(body);
    }

    @Override
    public String toString() {
        return "not(" + body + ")";
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj)
            return true;
        if (!(obj instanceof UExprNot))
            return false;
        UExprNot other = (UExprNot) obj;
        return body.equals(other.body);
    }
}