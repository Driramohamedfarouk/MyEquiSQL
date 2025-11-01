package org.example;

import org.apache.calcite.rel.RelNode;
import org.apache.calcite.sql.SqlNode;

// We will create this when we have a projection or group by.
public class UExprUsum extends Uexpr {
    // Has one child
    // The child represnet the UExpr of the ralation we're "looping" over.
    Uexpr child;

    public UExprUsum(SqlNode sqlNode) {
        super(sqlNode);
    }

    public UExprUsum(RelNode relNode) {
        super(relNode);
    }
}
