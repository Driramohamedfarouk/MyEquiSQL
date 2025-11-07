package org.example.uexpr;

import java.util.List;

/**
 * Base interface for U-expressions.
 */
public interface UExpr {
    UExprKind kind();

    List<UExpr> children();

    String toString();
}