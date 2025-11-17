package org.example.uexpr;

/*
For each UExpr, we need to know what tuple it is currently referring to.
 */
public class TupleExpr {
    public boolean isRawTuple;
    // Uniquely identifies a tuple.
    public String tupleName;
    public String attributeName;

    TupleExpr(String tupleName) {
        this.isRawTuple = true;
        this.tupleName = tupleName;
        this.attributeName = null;
    }

    TupleExpr(String parentTupleName, String attributeName) {
        this.isRawTuple = false;
        this.tupleName = parentTupleName;
        this.attributeName = attributeName;
    }

    @Override
    public String toString() {
        if (isRawTuple) {
            return tupleName;
        } else {
            return attributeName + "(" + tupleName + ")";
        }
    }
}
