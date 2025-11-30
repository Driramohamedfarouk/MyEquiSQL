package org.example;

import com.microsoft.z3.*;
import org.example.uexpr.*;

import java.awt.*;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class EquivalenceChecker {
    private final Context ctx;
    private final UExpr2SMT translator;

    public EquivalenceChecker(SchemaContraints schemaConstraints) {
        this.ctx = new Context();
        this.translator = new UExpr2SMT(ctx, schemaConstraints);
    }

    public void check(UExpr u1, UExpr u2) {
        ArithExpr z3Expr1;
        ArithExpr z3Expr2;

        if (u1.kind() != UExprKind.SUMMATION && u2.kind() != UExprKind.SUMMATION) {
            z3Expr1 = translator.translate(u1);
            z3Expr2 = translator.translate(u2);
        } else if (u1.kind() == UExprKind.SUMMATION && u2.kind() == UExprKind.SUMMATION) {
            UExprSummation sum1 = (UExprSummation) u1;
            UExprSummation sum2 = (UExprSummation) u2;
            if (sum1.children().size() !=  sum2.children().size()) {
                System.err.println("Cannot handle this case yet.");
                return;
            }
            z3Expr1 = translator.translate(sum1.children().get(0));
            z3Expr2 = translator.translate(sum2.children().get(0));

        } else {
            System.err.println("Cannot handle this case yet.");
            return;
        }
        BoolExpr finalformula = ctx.mkDistinct(z3Expr1, z3Expr2);

        printDebugInfo(z3Expr1, z3Expr2, finalformula);
        Solver solver = ctx.mkSolver();
        solver.add(finalformula);
        for (BoolExpr axiom : translator.getAxioms()) {
            solver.add(axiom);
        }
        Status status = solver.check();
        printResult(status);
    }

    private void printDebugInfo(ArithExpr e1, ArithExpr e2, BoolExpr finalformula) {
        System.out.println("\n--- SMT Expressions ---");
        System.out.println("Expr 1:\n" + e1.toString());
        System.out.println("Expr 2:\n" + e2.toString());

        Z3variableCollector collector = new Z3variableCollector();
        Set<Expr<?>> vars = new HashSet<>();
        collector.collectVariables(finalformula, vars);

        System.out.println("\nVariables involved:");
        for (Expr<?> v : vars) {
            System.out.println("- " + v + " : " + v.getSort());
        }
        System.out.println("\nSMT Formula : \n" + finalformula.toString());
    }

    private void printResult(Status status) {
        System.out.println("-------SMT Result : " + status);
        if (status == Status.SATISFIABLE) {
            System.out.println("The two queries are not equivalent.");
        } else if (status == Status.UNSATISFIABLE) {
            System.out.println("The two queries are equivalent.");
        } else {
            System.out.println("Z3 could not figure out if the two queries are equivalent or not.");
        }
    }
}