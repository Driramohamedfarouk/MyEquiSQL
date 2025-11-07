package org.example.uexpr;

import java.util.Collections;
import java.util.List;

/**
 * ||e||
 */
public class UExprDistinct implements UExpr {
    private final UExpr body;

    public UExprDistinct(UExpr body) {
        this.body = body;
    }

    public UExpr getBody() {
        return body;
    }

    @Override
    public UExprKind kind() {
        return UExprKind.DISTINCT;
    }

    @Override
    public List<UExpr> children() {
        return Collections.singletonList(body);
    }

    @Override
    public String toString() {
        return "||" + body + "||";
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj)
            return true;
        if (!(obj instanceof UExprDistinct))
            return false;
        UExprDistinct other = (UExprDistinct) obj;
        return body.equals(other.body);
    }
}