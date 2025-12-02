package org.example.uexpr;


import com.microsoft.z3.*;
import org.apache.calcite.linq4j.tree.Types;
import org.apache.calcite.rel.RelNode;
import org.apache.calcite.rel.type.RelDataType;
import org.apache.calcite.rex.*;

import java.util.List;

class ArithExprHelper extends RexVisitorImpl<ArithExpr> {

    private final Context z3_ctx;
    MyRexVisitor visitor;

    ArithExprHelper(MyRexVisitor visitor) {
        super(true);
        this.visitor = visitor;
        this.z3_ctx = visitor.z3_ctx;
    }

    @Override
    public ArithExpr visitInputRef(RexInputRef inputRef) {
//        System.out.println("Input ref: index=" + inputRef.getIndex());
//        System.out.println("Input ref: name=" + inputRef.getName());
//        System.out.println("Input ref: type=" + inputRef.getType());
        // We will create an uninterpreted function for the column.

        FuncDecl col = null;

        String colName = this.visitor.input.getRowType().getFieldList().get(inputRef.getIndex()).getName();
        System.out.println(colName);

        if (visitor.uExpr2SMT.attributes.containsKey(colName)) {
            col = visitor.uExpr2SMT.getOrCreateAttribute(colName, false);
        } else {
            // TODO(mfd) : The function returns the type of the tuple, for now we assume that all columns are integers.
            col = z3_ctx.mkFuncDecl(colName, visitor.uExpr2SMT.tuple_sort , z3_ctx.getIntSort());
            visitor.uExpr2SMT.attributes.put(colName, col);
        }
        // We need to get the variable from the UExpr

        // FIXME(mfd) : We need to get the tuple variable name from the UExpr.
        //  For now we assume that the tuple variable is always called "t0".
        //   because we still do not handle unbounded summation.
        ArithExpr res = (ArithExpr) z3_ctx.mkApp(col, this.visitor.uExpr2SMT.tuple_stack.peek());
        System.out.println("Res: " + res.toString());
        return res;
    }

    @Override
    public ArithExpr visitLiteral(RexLiteral literal) {
        System.out.println("Literal: " + literal.getValue());
        // TODO(mfd) : Return the Z3 type based on the literal type.
        return z3_ctx.mkInt(literal.getValueAs(Integer.class));
    }

    @Override
    public ArithExpr visitFieldAccess(RexFieldAccess fieldAccess) {
        System.out.println("Field access: " + fieldAccess.toString());
        System.out.println("Field access: " + fieldAccess.getReferenceExpr().toString());
        System.out.println("Field access: " + fieldAccess.getField().getName());
        System.out.println("Field access: " + fieldAccess.getField().getType());
        // throw exception if the field is not an integer.
        // if (fieldAccess.getField().getType() ) {}
        String fieldName = fieldAccess.getField().getName();
        FuncDecl col = null;
        if (visitor.uExpr2SMT.attributes.containsKey(fieldName)) {
            col = visitor.uExpr2SMT.attributes.get(fieldName);
        } else {
            // XXX(mfd) : We always assume that all columns are integers.
            col = z3_ctx.mkFuncDecl(fieldName, visitor.uExpr2SMT.tuple_sort , visitor.uExpr2SMT.z3_ctx.getIntSort());
            visitor.uExpr2SMT.attributes.put(fieldName, col);
        }
        if (fieldAccess.getReferenceExpr() instanceof RexCorrelVariable) {
            RexCorrelVariable correlVariable = (RexCorrelVariable) fieldAccess.getReferenceExpr();
            // Normally I should get the variable at depth - 1 from the stack.
            ArithExpr res = (ArithExpr) z3_ctx.mkApp(col, visitor.uExpr2SMT.global_tuple);
            System.out.println("Res: " + res.toString());
            return res;
        } else {
            throw new UnsupportedOperationException("Unsupported operator: " + fieldAccess.toString());
        }
    }

    @Override
    public ArithExpr visitLocalRef(RexLocalRef localRef) {
        throw new UnsupportedOperationException("Unsupported operator: " + localRef.toString());
    }

    @Override
    public ArithExpr visitOver(RexOver over) {
        throw new UnsupportedOperationException("Unsupported operator: " + over.toString());
    }

    @Override
    public ArithExpr visitCorrelVariable(RexCorrelVariable correlVariable) {
        System.out.println("Correl variable: " + correlVariable.getName());
        System.out.println("Correl variable: " + correlVariable.getType());
        //  XXX(mfd) : Since for now we support only one depth of nesting, we can assume that
        //  the correlVariable is always the global unique tuple named "t".
        throw new UnsupportedOperationException("Unsupported operator: " + correlVariable.toString());
    }

    @Override
    public ArithExpr visitDynamicParam(RexDynamicParam dynamicParam) {
        throw new UnsupportedOperationException("Unsupported operator: " + dynamicParam.toString());
    }
}

/*
  Traverses the Relational Expression tree. Which is basically the expression in the WHERE clause.
*/
public class MyRexVisitor extends RexVisitorImpl<BoolExpr> {

    public final Context z3_ctx;

    ArithExprHelper helper;

    RelNode input;

    UExpr2SMT uExpr2SMT;


    public MyRexVisitor(UExpr2SMT uExpr2SMT, RelNode input) {
        super(true);
        this.uExpr2SMT = uExpr2SMT;
        this.z3_ctx = uExpr2SMT.z3_ctx;
        this.helper = new ArithExprHelper(this);
        this.input = input;
    }

    @Override
    public BoolExpr visitCall(RexCall call) {
        System.out.println("Visiting call: " + call.getOperator().getName());
        String op = call.getOperator().getName();
        List<RexNode> operands = call.getOperands();

        // TODO(mfd) : For now I assume that the input to binary arithmetic operators is either a literal
        //  or a reference to a column. But SQL Accept that operand can be a nested SQL query that returns a single column.
        //  We need to handle that case.
        BoolExpr res = null;
        switch (op) {
            case "=":
                res =  z3_ctx.mkEq(operands.get(0).accept(helper), operands.get(1).accept(helper));
                System.out.println("Eq: " + res.toString());
                break;
            case "<":
               return z3_ctx.mkLt(operands.get(0).accept(helper), operands.get(1).accept(helper));
            case ">":
                return z3_ctx.mkGt(operands.get(0).accept(helper), operands.get(1).accept(helper));
            case "<=":
                return z3_ctx.mkLe(operands.get(0).accept(helper), operands.get(1).accept(helper));
            case ">=":
                return z3_ctx.mkGe(operands.get(0).accept(helper), operands.get(1).accept(helper));
            case "AND":
                return z3_ctx.mkAnd(operands.stream().map(o -> o.accept(this)).toArray(BoolExpr[]::new));
            case "OR":
                return z3_ctx.mkOr(operands.stream().map(o -> o.accept(this)).toArray(BoolExpr[]::new));
            case "NOT":
                return z3_ctx.mkNot(operands.get(0).accept(this));
            default:
                throw new UnsupportedOperationException("Unsupported operator: " + op);
        }
        return res;
    }

    @Override
    public BoolExpr visitInputRef(RexInputRef inputRef) {
        System.out.println("Input ref: index=" + inputRef.getIndex());
        return null;
    }

    @Override
    public BoolExpr visitLiteral(RexLiteral literal) {
        System.out.println("Literal: " + literal.getValue());
        return null;
    }

}