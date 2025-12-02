package org.example.uexpr;

import org.apache.calcite.rex.RexCall;

import java.util.List;

public class UExprEquiJoinPredicate implements UExpr {
    String t0;
    String a0;
    String t1;
    String a1;
    String predicate;
    RexCall join_cond;

    UExprEquiJoinPredicate(String t0, String a0, String t1, String a1, RexCall join_cond) {
        this.t0 = t0;
        this.a0 = a0;
        this.t1 = t1;
        this.a1 = a1;
        this.predicate = a0 + "(" + t0 + ") = " + a1 + "(" + t1+ ")";
        this.join_cond = join_cond;
    }

    @Override
    public UExprKind kind() { return UExprKind.EQUIJOIN_PREDICATE; }

    @Override
    public List<UExpr> children() {
        return List.of();
    }

    @Override
    public String toString() {
        return "[" + predicate + "]";
    }
}
