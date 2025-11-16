package org.example.uexpr;


import com.microsoft.z3.*;
import org.apache.calcite.rel.logical.LogicalFilter;
import org.apache.calcite.rex.RexNode;

import java.util.HashMap;
import java.util.Map;

public class UExpr2SMT {
    Context z3_ctx;
    // Store here for now.
    Sort tuple_sort;

    public Map<String, FuncDecl> rel_funcdecls;
    // This represent the single tuple to verify at this scope.
    // it will have the name "t",
    Expr global_tuple;

    /*
    These functions for each attribute, takes a tuple as input and returns
    the values of the attribute for that tuple.
     */
    public Map<String, FuncDecl> attributes;

    public UExpr2SMT(Context context) {
        this.z3_ctx = context;
        this.tuple_sort = z3_ctx.mkUninterpretedSort("Tuple");
        this.rel_funcdecls = new HashMap<>();
        this.attributes = new HashMap<>();
        this.global_tuple = z3_ctx.mkConst("t", tuple_sort);
    }

    ArithExpr transformAdd(UExpr uexpr) {
        UExprAdd add_uexpr = (UExprAdd) uexpr;
        // Create a list of Arithmetic Expression, one for each child of the Sum
        int size = add_uexpr.getTerms().size();
        ArithExpr[] children = new ArithExpr[size];
        for (int i = 0; i < size; i++) {
            children[i] = translate(add_uexpr.getTerms().get(i));
        }
        ArithExpr arithExpr = z3_ctx.mkAdd(children);
        return arithExpr;
    }

    ArithExpr transformMul(UExpr uexpr) {
        UExprProduct mul_uexpr = (UExprProduct) uexpr;
        int size = mul_uexpr.getFactors().size();
        ArithExpr[] children = new ArithExpr[size];
        for (int i = 0; i < size; i++) {
            children[i] = translate(mul_uexpr.getFactors().get(i));
        }
        ArithExpr arithExpr = z3_ctx.mkMul(children);
        return arithExpr;
    }

    // The predicate is a Boolean expression, How to treat it as an arithmetic expression ?
    ArithExpr transformPredicate(UExprPredicate predicate) {
        // The predicate could contain a sub expression
        // How does calcite store the formula ?
        LogicalFilter filter = predicate.filter;
        RexNode cond = filter.getCondition();
        // We will first create a Boolean Epression

        BoolExpr z3_cond = (BoolExpr) cond.accept(new MyRexVisitor(this, filter.getInput()));

        // Is there a better way to convert the Boolean expression to an arithmetic expression
        // than doing ITE feature of ?
        return (ArithExpr) z3_ctx.mkITE(z3_cond, z3_ctx.mkInt(1), z3_ctx.mkInt(0));
    }

    ArithExpr translateTable(UExprTable table) {
        // Create an uninterpreted function for the table
        System.out.println("Table: " + table.getTableName());
        // The table should have a single tuple variable
        System.out.println(table.getTupleVar());
        // XXX(mfd) : For now , we will create the function here,
        // But I think better to define the function upon schema parsing.
        // We need to create a Sort that represents tuple.
        // Do we need a sort for each schema ?

        // All relation are represented as uninterpreted functions.
        FuncDecl rel = null;
        if (rel_funcdecls.containsKey(table.getTableName())) {
            rel = rel_funcdecls.get(table.getTableName());
        } else {
            rel = z3_ctx.mkFuncDecl(table.getTableName(), tuple_sort, z3_ctx.getIntSort());
            rel_funcdecls.put(table.getTableName(), rel);
        }
        ArithExpr f = (ArithExpr) rel.apply(global_tuple);
        System.out.println("Func Apply : " + f.toString());
        return f;
    }

    ArithExpr transformDistinct(UExprDistinct uexpr) {
        if (uexpr.children().size() != 1) {
            throw new UnsupportedOperationException("Distinct should have only one child");
        }
        ArithExpr child = translate(uexpr.children().get(0));
        BoolExpr z3_cond = z3_ctx.mkGt(child, z3_ctx.mkInt(0));
        return (ArithExpr) z3_ctx.mkITE(z3_cond, z3_ctx.mkInt(1), z3_ctx.mkInt(0));
    }

    public ArithExpr translate(UExpr uexpr) {
        // The translation should be recursive.
//        System.out.println("UExpr: " + uexpr.toString());
        switch (uexpr.kind()) {
            case TABLE:
                // Transform to uninterpreted function of the relation
                // System.out.println("Table: " + uexpr.toString());
                return translateTable((UExprTable) uexpr);
            case PREDICATE:
                // System.out.println("Predicate: " + uexpr.toString());
                return transformPredicate((UExprPredicate) uexpr);
            case ADD:
                return transformAdd(uexpr);
            case MULTIPLY:
                return transformMul(uexpr);
            case DISTINCT:
                return transformDistinct((UExprDistinct) uexpr);
            case RAW_PREDICATE:
                return transformRawEqPredicate((UExprRawPredicate) uexpr);
            case SUMMATION:
                // Assumes the Uexpr is already in Normalized form.
                return translate(uexpr.children().get(0));
        }
        return null;
    }

    private ArithExpr transformRawEqPredicate(UExprRawPredicate uexpr) {
        Expr t = z3_ctx.mkConst(uexpr.tupleName, tuple_sort);
        FuncDecl attr = z3_ctx.mkFuncDecl(uexpr.attributeName, tuple_sort, tuple_sort);
//        ArithExpr aoft = (ArithExpr) z3_ctx.mkApp(attr, t);
        BoolExpr z3_cond = z3_ctx.mkEq(global_tuple, z3_ctx.mkApp(attr, t));
        // TODO(mfd) : Create a helper Bool2ArithExpr function.
        return (ArithExpr) z3_ctx.mkITE(z3_cond, z3_ctx.mkInt(1), z3_ctx.mkInt(0));
    }
}
