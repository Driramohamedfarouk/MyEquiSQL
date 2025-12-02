package org.example.uexpr;


import com.microsoft.z3.*;
import org.apache.calcite.rel.logical.LogicalFilter;
import org.apache.calcite.rex.RexNode;
import org.example.ForeignKeyInfo;
import org.example.SchemaContraints;

import java.util.*;

public class UExpr2SMT {
    Context z3_ctx;
    // Store here for now.
    Sort tuple_sort;

    public Map<String, FuncDecl> rel_funcdecls;
    // This represent the single tuple to verify at this scope.
    // it will have the name "t",
    Expr global_tuple;
    FuncDecl is_null;
    // A concat uninterpreted function that takes two tuples and returns a tuple.
    FuncDecl concat;

    Stack<Expr> tuple_stack;
    // maps a tuple name to the Z3 Object constant.
    Map<String, Expr> tuple_map;
    // These represent the bound vars in the current scope.
    Set<Expr> bound_vars;

    /*
    These functions for each attribute, takes a tuple as input and returns
    the values of the attribute for that tuple.
     */
    public Map<String, FuncDecl> attributes;
    public Map<String, FuncDecl> attributes_tuple;
    public Map<String, FuncDecl> null_functions;
    private final SchemaContraints schemaConstraints;
    private final List<BoolExpr> axioms = new ArrayList<>();
    public List<BoolExpr> getAxioms() {
        return axioms;
    }
    public UExpr2SMT(Context context, SchemaContraints schemaConstraints) {
        this.z3_ctx = context;
        this.tuple_sort = z3_ctx.mkUninterpretedSort("Tuple");
        this.rel_funcdecls = new HashMap<>();
        this.attributes = new HashMap<>();
        this.attributes_tuple = new HashMap<>();
        this.null_functions = new HashMap<>();
        this.global_tuple = z3_ctx.mkConst("t", tuple_sort);
        this.is_null = z3_ctx.mkFuncDecl("is_null", tuple_sort, z3_ctx.getBoolSort());
        this.tuple_stack = new Stack<>();
        this.tuple_stack.push(global_tuple);
        this.tuple_map = new HashMap<>();
        this.tuple_map.put("t", global_tuple);
        this.schemaConstraints = schemaConstraints;
        this.concat = z3_ctx.mkFuncDecl("concat", new Sort[]{tuple_sort, tuple_sort} , tuple_sort);
        this.bound_vars = new HashSet<>();
    }

    public FuncDecl getOrCreateAttribute(String colName, boolean returns_tuple) {
        if (!returns_tuple && attributes.containsKey(colName)) {
            return attributes.get(colName);
        }
        if (returns_tuple && attributes_tuple.containsKey(colName+"_t")) {
            return attributes_tuple.get(colName+"_t");
        }
        FuncDecl valFunc = null;
        if (returns_tuple) {
            valFunc = z3_ctx.mkFuncDecl(colName+"_t", new Sort[]{tuple_sort}, tuple_sort);
            attributes_tuple.put(colName+"_t", valFunc);
        } else {
            valFunc = z3_ctx.mkFuncDecl(colName, tuple_sort, z3_ctx.getIntSort());
            attributes.put(colName, valFunc);
        }
        FuncDecl nullFunc = z3_ctx.mkFuncDecl(colName + "_is_null", tuple_sort, z3_ctx.getBoolSort());
        null_functions.put(colName, nullFunc);
        if (!isColumnNullable(null, colName)) {
            Expr t_gen = z3_ctx.mkConst("t_gen_" + colName, tuple_sort);

            BoolExpr alwaysNotNull = z3_ctx.mkForall(
                new Expr[]{t_gen},
                z3_ctx.mkEq(
                        z3_ctx.mkApp(nullFunc, t_gen),
                        z3_ctx.mkFalse()
                ),
                1, null, null, null, null
            );
            axioms.add(alwaysNotNull);
            System.out.println("Generated Axiom: " + colName + " is never NULL.");
        }
        return valFunc;
    }


    private void generateFKAxioms(String tableName, FuncDecl tableFunc) {
        if (!schemaConstraints.getForeignKeys().containsKey(tableName)) return;

        System.out.println("Generating FK Axioms for Table: " + tableName);
        for (ForeignKeyInfo fk : schemaConstraints.getForeignKeys().get(tableName)) {
            FuncDecl myColFunc = getOrCreateAttribute(fk.myCol, false); // Child column
            FuncDecl targetTableFunc = rel_funcdecls.get(tableName);
            FuncDecl targetColFunc = getOrCreateAttribute(fk.targetCol, false);

            Expr t_child = z3_ctx.mkConst("t_child_" + tableName, tuple_sort);
            Expr t_parent = z3_ctx.mkConst("t_parent_" + fk.targetTable, tuple_sort);
            System.out.println("FK: " + t_child + " -> " + t_parent);


            BoolExpr childExists = z3_ctx.mkGt((ArithExpr) tableFunc.apply(t_child), z3_ctx.mkInt(0));
            BoolExpr parentExists = z3_ctx.mkGt((ArithExpr) targetTableFunc.apply(t_parent), z3_ctx.mkInt(0));
            BoolExpr valuesMatch = z3_ctx.mkEq(
                    z3_ctx.mkApp(myColFunc, t_child),
                    z3_ctx.mkApp(targetColFunc, t_parent)
            );

            BoolExpr existsParent = z3_ctx.mkExists(
                    new Expr[]{t_parent},
                    z3_ctx.mkAnd(parentExists, valuesMatch),
                    1, null, null, null, null
            );

            BoolExpr fkAxiom = z3_ctx.mkForall(
                    new Expr[]{t_child},
                    z3_ctx.mkImplies(childExists, existsParent),
                    1, null, null, null, null
            );

//            axioms.add(fkAxiom);
        }
    }
    private void generateUniqueAxioms(String tableName, FuncDecl tableFunc) {
        if (schemaConstraints.getUniquenessConstraints() == null || !schemaConstraints.getUniquenessConstraints().containsKey(tableName)) return;

        List<Set<String>> keysList = schemaConstraints.getUniquenessConstraints().get(tableName);

        Expr t1 = z3_ctx.mkConst("t_uniq_1_" + tableName, tuple_sort);
        Expr t2 = z3_ctx.mkConst("t_uniq_2_" + tableName, tuple_sort);

        for (Set<String> keyColumns : keysList) {
            List<BoolExpr> columnMatches = new ArrayList<>();

            for (String colName : keyColumns) {
                FuncDecl colFunc = getOrCreateAttribute(colName, false);
                BoolExpr match = z3_ctx.mkEq(
                        z3_ctx.mkApp(colFunc, t1),
                        z3_ctx.mkApp(colFunc, t2)
                );
                columnMatches.add(match);
            }

            BoolExpr allKeysMatch = z3_ctx.mkAnd(columnMatches.toArray(new BoolExpr[0]));

            BoolExpr t1_exists = z3_ctx.mkGt((ArithExpr) tableFunc.apply(t1), z3_ctx.mkInt(0));
            BoolExpr t2_exists = z3_ctx.mkGt((ArithExpr) tableFunc.apply(t2), z3_ctx.mkInt(0));

            BoolExpr axiom = z3_ctx.mkForall(
                    new Expr[]{t1, t2},
                    z3_ctx.mkImplies(
                            z3_ctx.mkAnd(t1_exists, t2_exists, allKeysMatch),
                            z3_ctx.mkEq(t1, t2)
                    ),
                    1, null, null, null, null
            );

            axioms.add(axiom);
        }
    }

    ArithExpr Z3_Bool2Arith(BoolExpr bool_expr) {
        return (ArithExpr) z3_ctx.mkITE(bool_expr, z3_ctx.mkInt(1), z3_ctx.mkInt(0));
    }

    private boolean isColumnNullable(String tableName, String colName) {
        if (tableName != null) {
            if (schemaConstraints.getNullabilityConstraints().containsKey(tableName)) {
                return schemaConstraints.getNullabilityConstraints().get(tableName).getOrDefault(colName, true);
            }
        }
        else {
            for (Map<String, Boolean> tableCols : schemaConstraints.getNullabilityConstraints().values()) {
                if (tableCols.containsKey(colName)) {
                    return tableCols.get(colName);
                }
            }
        }
        return true;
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

    // TODO(mfd) : refactor this and the RAW predicate one with the 2BoolExpr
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
        return Z3_Bool2Arith(z3_cond);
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
            generateUniqueAxioms(table.getTableName(), rel);
            generateFKAxioms(table.getTableName(), rel);
        }
        // Look it up into the map
        Expr t = tuple_map.get(table.getTupleVar());
        ArithExpr f = (ArithExpr) rel.apply(t);
        System.out.println("Func Apply : " + f.toString());
        return f;
    }

    ArithExpr transformDistinct(UExprDistinct uexpr) {
        System.out.println("Distinct: " + uexpr.toString());
        System.out.println("Children: " + uexpr.children().get(0).toString());
        if (uexpr.children().size() != 1) {
            throw new UnsupportedOperationException("Distinct should have only one child");
        }
        // XXX(mfd) : If the son of the distinct is a sum, we can remove the sum and
        // transform the whole Expression into a Bool expression : Exists Tuple.
        UExpr childUexpr = uexpr.children().get(0);
        // print childUexpr kind
        System.out.println("Child UExpr Kind: " + childUexpr.kind());
        if (childUexpr.kind() == UExprKind.SUMMATION) {
            UExprSummation sumUexpr = (UExprSummation) childUexpr;
            System.out.println("Bounded Vars " + sumUexpr.getBoundVars());
            // Add all the bound variables to the tuple_map
            Expr[] bound_vars = new Expr[sumUexpr.boundVars.size()];
            int i = 0;
            for (String boundVarName : sumUexpr.getBoundVars()) {
                assert(!tuple_map.containsKey(boundVarName));
                Expr boundTuple = z3_ctx.mkConst(boundVarName, tuple_sort);
                bound_vars[i++] = boundTuple;
                tuple_map.put(boundVarName, boundTuple);
            }
            // HACKY(mfd) : Need to change this later.
            if (sumUexpr.getBoundVars().size() == 1) {
                tuple_stack.push(bound_vars[0]);
            }
            // Print the sum body
            System.out.println("Sum Body: " + sumUexpr.getBody().toString());
            // TODO(mfd) : We need to return the expression as a Bool Expression.
            BoolExpr sumBody = translate2Bool(sumUexpr.getBody());
            // Remove the tuple variable from the map.
            for (String boundVarName : sumUexpr.boundVars) {
                assert tuple_map.containsKey(boundVarName);
                tuple_map.remove(boundVarName);
            }
            if (sumUexpr.getBoundVars().size() == 1) {
                tuple_stack.push(bound_vars[0]);
            }
            System.out.println("Sum Body: " + sumBody.toString());
            BoolExpr z3_cond = z3_ctx.mkExists(bound_vars, sumBody, 1, null, null, null, null);
            ArithExpr res = Z3_Bool2Arith(z3_cond);
            System.out.println("Distinct: " + res.toString());
            return res;
        }
        ArithExpr child = translate(childUexpr);
        BoolExpr z3_cond = z3_ctx.mkGt(child, z3_ctx.mkInt(0));
        return (ArithExpr) z3_ctx.mkITE(z3_cond, z3_ctx.mkInt(1), z3_ctx.mkInt(0));
    }

    public ArithExpr translate(UExpr uexpr) {
        // The translation should be recursive.
        System.out.println("Translating UExpr: " + uexpr.toString());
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
                throw new UnsupportedOperationException("Should carefully handle the change of scope here");
                //return translate(uexpr.children().get(0));
            case NOT:
                System.out.println("Not: " + uexpr.children().get(0).toString());
                return (ArithExpr) z3_ctx.mkITE(z3_ctx.mkGt(translate(uexpr.children().get(0)), z3_ctx.mkInt(0)), z3_ctx.mkInt(0), z3_ctx.mkInt(1));
            case IS_NULL_PREDICATE:
                return transformIsNullPredicate((UExprIsNullColPredicate) uexpr);
            case CONCAT_PREDICATE:
                return transformConcatPredicate((UExprPredicateConcat) uexpr);
            case TRIVIAL_PREDICATE:
                UExprTrivialPredicate trivial_predicate = (UExprTrivialPredicate) uexpr;
                if (trivial_predicate.value == true) {
                    return z3_ctx.mkInt(1);
                } else {
                    return z3_ctx.mkInt(0);
                }
            default:
                throw new UnsupportedOperationException("Unsupported UExpr: " + uexpr.toString());
        }
        // return null;
    }

    private ArithExpr transformSummation(UExprSummation uexpr) {
        // First we need to add the bound variables.
        // Some sanity checks.
        uexpr.boundVars.forEach(boundVar -> {
           // Make sure the tuple variable is not already in the stack.
           assert (!tuple_stack.contains(tuple_map.get(boundVar)));
        });
        uexpr.boundVars.forEach(boundVar -> {
            // create a new tuple Sort
            Expr boundTuple = z3_ctx.mkConst(boundVar, tuple_sort);
            bound_vars.add(boundTuple);
        });
        System.exit(0);
        return null;
    }

    private BoolExpr transformConcatPredicate2Bool(UExprPredicateConcat uexpr) {
        Expr t0 = tuple_map.get(uexpr.t0);
        Expr t1 = tuple_map.get(uexpr.t1);
        Expr t = tuple_map.get(uexpr.concatenated_tuple);
        assert tuple_stack.peek() == t;
        return z3_ctx.mkEq(t, z3_ctx.mkApp(concat, t0, t1));
    }

    private ArithExpr transformConcatPredicate(UExprPredicateConcat uexpr) {
        return Z3_Bool2Arith(transformConcatPredicate2Bool(uexpr));
    }

    private ArithExpr transformIsNullPredicate(UExprIsNullColPredicate uexpr) {
        return Z3_Bool2Arith(transformIsNullPredicate2Bool(uexpr));
    }

    /**
     * XXX(mfd) : This Raw Eq Predicate is a special UExpr that is used only inside the summation
     * to implement the
     */
    private ArithExpr transformRawEqPredicate(UExprRawPredicate uexpr) {
        return Z3_Bool2Arith(transformRawEqPredicate2Bool(uexpr));
    }

    BoolExpr trandformTable2Bool(UExprTable uexpr) {
        return z3_ctx.mkGt(translateTable(uexpr), z3_ctx.mkInt(0));
    }

    BoolExpr transformAdd2Bool(UExprAdd add_uexpr) {
        int size = add_uexpr.getTerms().size();
        BoolExpr[] children = new BoolExpr[size];
        for (int i = 0; i < size; i++) {
            children[i] = translate2Bool(add_uexpr.getTerms().get(i));
        }
        BoolExpr expr = z3_ctx.mkOr(children);
        return expr;
    }

    BoolExpr transformMul2Bool(UExprProduct mul_uexpr) {
        int size = mul_uexpr.getFactors().size();
        BoolExpr[] children = new BoolExpr[size];
        for (int i = 0; i < size; i++) {
            children[i] = translate2Bool(mul_uexpr.getFactors().get(i));
        }
        BoolExpr expr = z3_ctx.mkAnd(children);
        return expr;
    }

    BoolExpr transformPredicate2Bool(UExprPredicate predicate) {
        // The predicate could contain a sub expression
        // How does calcite store the formula ?
        LogicalFilter filter = predicate.filter;
        RexNode cond = null;
        if (predicate.type == UExprPredicate.UExprPredicateType.DEFAULT) {
            cond = predicate.filter.getCondition();
        } else {
            System.out.println("Predicate is null");
            cond = predicate.call;
            System.out.println("Call: " + cond.toString());
        }

        BoolExpr z3_cond = cond.accept(new MyRexVisitor(this, filter.getInput()));

        System.out.println("z3_cond: " + z3_cond);
        return  z3_cond;
    }

    private BoolExpr transformRawEqPredicate2Bool(UExprRawPredicate uexpr) {
        /// TOO_HACKY(mfd): Since I know that the only case where we do
        /// equality in projection of the form a1(t1) = a2(t2) only in
        /// the WHERE a1 IN case, I will treat them as an integer equality
        ///  since we already assume that all columns are integers.
        boolean is_column_nullable = isColumnNullable(null, uexpr.attributeName);
        boolean treat_as_integer_equality = !is_column_nullable && !uexpr.tupleExpr.isRawTuple;
        Expr t = tuple_map.get(uexpr.tupleExpr.tupleName);
        Expr t1 = tuple_map.get(uexpr.tupleName);
        FuncDecl attr = getOrCreateAttribute(uexpr.attributeName, !treat_as_integer_equality);
        Expr lhs_expr = null;
        if (uexpr.tupleExpr.isRawTuple) {
            lhs_expr = t;
        } else {
            // Make a function call to the tuple variable.
            FuncDecl f = getOrCreateAttribute(uexpr.tupleExpr.attributeName, !treat_as_integer_equality);
            lhs_expr = f.apply(t);
        }
        BoolExpr z3_cond = z3_ctx.mkEq(lhs_expr, z3_ctx.mkApp(attr, t1));
        return z3_cond;
    }

BoolExpr transformIsNullPredicate2Bool(UExprIsNullColPredicate uexpr) {
    String colName = uexpr.tupleExpr.attributeName;
    Expr t = tuple_map.get(uexpr.tupleExpr.tupleName);
    if (!isColumnNullable(null, colName)) {
        return z3_ctx.mkFalse();
    }
    if (!attributes.containsKey(colName)) {
        getOrCreateAttribute(colName, false);
    }
    FuncDecl nullFunc = null_functions.get(colName);
    return (BoolExpr) z3_ctx.mkApp(nullFunc, t);
}
    /*
    Used for where we only care whether the Uexpr result is empty or not,
    which mainly happens when the uexpr is inside a squash or inside a
    not().
     */
    BoolExpr translate2Bool(UExpr uexpr) {
        switch (uexpr.kind()) {
            case TABLE -> {
                return trandformTable2Bool((UExprTable) uexpr);
            }
            case ADD -> {
                return transformAdd2Bool((UExprAdd) uexpr);
            }
            case MULTIPLY -> {
                return transformMul2Bool((UExprProduct) uexpr);
            }
            case PREDICATE -> {
                return transformPredicate2Bool((UExprPredicate) uexpr);
            }
            case RAW_PREDICATE -> {
                return transformRawEqPredicate2Bool((UExprRawPredicate) uexpr);
            }
            case CONCAT_PREDICATE -> {
                return transformConcatPredicate2Bool((UExprPredicateConcat) uexpr);
            }
            case EQUIJOIN_PREDICATE -> {
                return transformEquiJoinPredicate2Bool((UExprEquiJoinPredicate) uexpr);
            }
            case NOT -> {
                return (BoolExpr) z3_ctx.mkITE(translate2Bool(uexpr.children().get(0)), z3_ctx.mkFalse(), z3_ctx.mkTrue());
            }
            case IS_NULL_PREDICATE -> {
                return transformIsNullPredicate2Bool((UExprIsNullColPredicate) uexpr);
            }
            ///  HACKY(mfd) : If I find a summation inside a translate as Bool, Then I know that
            ///  this is equivalent to a summation that is squash, because squash is idempotent.
            ///  This saves me a lot the hassle of normalizing the UExpr or bringing all sums outside.
            ///  Although I feel we need to do that at the end.
            case SUMMATION -> {
                return transformSummationAsBoolExpr((UExprSummation)uexpr);
            }
            case DISTINCT -> {
                return translate2Bool(uexpr.children().get(0));
            }
            default -> {
                throw new UnsupportedOperationException("Translate2Bool Unsupported UExpr: " + uexpr.toString());
            }
        }
    }

    private BoolExpr transformSummationAsBoolExpr(UExprSummation sumUexpr) {
        // Add all the bound variables to the tuple_map
        Expr[] bound_vars = new Expr[sumUexpr.boundVars.size()];
        int i = 0;
        for (String boundVarName : sumUexpr.getBoundVars()) {
            assert(!tuple_map.containsKey(boundVarName));
            Expr boundTuple = z3_ctx.mkConst(boundVarName, tuple_sort);
            bound_vars[i++] = boundTuple;
            tuple_map.put(boundVarName, boundTuple);
        }
        // HACKY(mfd) : Need to change this later.
        if (sumUexpr.getBoundVars().size() == 1) {
            tuple_stack.push(bound_vars[0]);
        }
        // Print the sum body
        System.out.println("Sum Body: " + sumUexpr.getBody().toString());
        // TODO(mfd) : We need to return the expression as a Bool Expression.
        BoolExpr sumBody = translate2Bool(sumUexpr.getBody());
        // Remove the tuple variable from the map.
        for (String boundVarName : sumUexpr.boundVars) {
            assert tuple_map.containsKey(boundVarName);
            tuple_map.remove(boundVarName);
        }
        if (sumUexpr.getBoundVars().size() == 1) {
            tuple_stack.push(bound_vars[0]);
        }
        System.out.println("Sum Body: " + sumBody.toString());
        BoolExpr z3_cond = z3_ctx.mkExists(bound_vars, sumBody, 1, null, null, null, null);
        return z3_cond;
    }

    private BoolExpr transformEquiJoinPredicate2Bool(UExprEquiJoinPredicate uexpr) {
        Expr t0 = tuple_map.get(uexpr.t0);
        Expr t1 = tuple_map.get(uexpr.t1);
        FuncDecl attr0 = getOrCreateAttribute(uexpr.a0, false);
        FuncDecl attr1 = getOrCreateAttribute(uexpr.a1, false);
        Expr lhs_expr = z3_ctx.mkApp(attr0, t0);
        Expr rhs_expr = z3_ctx.mkApp(attr1, t1);
        return z3_ctx.mkEq(lhs_expr, rhs_expr);
    }

}
