package org.example.uexpr;

import java.util.Collections;
import java.util.List;

public class UExprTable implements UExpr {
    private final String tableName;
    private final String tupleVar;

    public UExprTable(String tableName, String tupleVar) {
        this.tableName = tableName;
        this.tupleVar = tupleVar;
    }

    public UExprTable(String tableName, TupleExpr tupleExpr) {
        this.tableName = tableName;
        this.tupleVar = tupleExpr.tupleName;
    }

    public String getTableName() {
        return tableName;
    }

    public String getTupleVar() {
        return tupleVar;
    }

    @Override
    public UExprKind kind() {
        return UExprKind.TABLE;
    }

    @Override
    public List<UExpr> children() {
        return Collections.emptyList();
    }

    @Override
    public String toString() {
        return tableName + "(" + tupleVar + ")";
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj)
            return true;
        if (!(obj instanceof UExprTable))
            return false;
        UExprTable other = (UExprTable) obj;
        return tableName.equals(other.tableName) && tupleVar.equals(other.tupleVar);
    }
}