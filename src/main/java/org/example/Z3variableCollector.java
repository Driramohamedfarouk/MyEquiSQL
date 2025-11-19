package org.example;

import com.microsoft.z3.Expr;
import com.microsoft.z3.Quantifier;
import java.util.Set;

public class Z3variableCollector {

    public void collectVariables(Expr<?> expr, Set<Expr<?>> vars) {
        if (expr == null)
            return;
        if (expr.isQuantifier()) {
            Quantifier q = (Quantifier) expr;
            collectVariables(q.getBody(), vars);
            return;
        }
        if (expr.isApp()) {
            if (expr.isConst() && expr.getFuncDecl().getDomainSize() == 0) {
                vars.add(expr);
                return;
            }
            for (Expr<?> arg : expr.getArgs()) {
                collectVariables(arg, vars);
            }
        }
    }
}

