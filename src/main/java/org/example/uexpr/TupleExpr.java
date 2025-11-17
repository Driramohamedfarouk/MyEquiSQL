package org.example.uexpr;

/*
For each UExpr, we need to know what tuple it is currently referring to.
XXX(mfd) : For now the tuple is either a raw tuple or an attribute of a raw tuple.
But this should be defined recursively since we can have a1(a2(t)) as a tuple. But these
appear when we have two or level nesting in the query which we do not support yet.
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
