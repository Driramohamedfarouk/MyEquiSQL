package org.example;


import com.microsoft.z3.Expr;
import com.microsoft.z3.enumerations.Z3_decl_kind;

import java.util.Set;

/*
 This is a debugging helper class for Z3 formulas.
 */
public class Z3variableCollector {
    void collectVariables(Expr<?> expr, Set<Expr<?>> vars) {
        if (expr.isConst() && expr.getNumArgs() == 0 && expr.getFuncDecl().getDeclKind() == Z3_decl_kind.Z3_OP_UNINTERPRETED) {
            vars.add(expr);
        }
        for (int i = 0; i < expr.getNumArgs(); i++) {
            collectVariables(expr.getArgs()[i], vars);
        }
    }
}
