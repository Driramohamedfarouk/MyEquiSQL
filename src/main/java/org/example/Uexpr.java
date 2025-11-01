package org.example;

import org.apache.calcite.rel.RelNode;
import org.apache.calcite.rel.RelVisitor;
import org.apache.calcite.sql.*;

/**
 * A Uexpr will be modeled by a Tree node.
 * We will have the default type of expression.
 * Addition expression, multuply expression,
 * A predicate expression,
 * Will we have unbounded summation expressions?
 * not() expression,
 * squash expression,
 *
 */
public class Uexpr {

    // public UexprNode root;
    public Uexpr(SqlNode sqlNode) {
        // Create a Uexpr from a SqlNode
        // We will start by handeling the simple case of
        // SELECT * FROM table;
        // The Uexpr will be that of the relation table.
        SqlSelect select = (SqlSelect) sqlNode;
        SqlNode from = select.getFrom();
        if (from instanceof SqlBasicCall call) {
            System.out.println("Call");
            System.out.println(call.getOperator().getName());
        } else if (from instanceof SqlJoin join) {
            if (join.getJoinType() == JoinType.COMMA) {
                System.out.println("Join list");
            } else if (join.getJoinType() == JoinType.INNER) {
                System.out.println("Inner join");
            }
        } else if (from instanceof SqlIdentifier identifier) {
            System.out.println("Table name :  " + identifier.toString());
            // Here the simplest case, Just one relation.
        } else if (from instanceof SqlSelect nestedSelect) {
            System.out.println("Nested select");
        } else if (from == null) {
            System.out.println("No FROM clause");
        } else {
            System.out.println("Unknown FROM clause");
            System.out.println("FROM clause type: " + from.getClass().getSimpleName());
            System.out.println("FROM clause kind: " + from.getKind());
            System.out.println(sqlNode.toString());
        }
    }

    public Uexpr(RelNode relNode) {
        RelVisitor visitor = new RelVisitor() {
            @Override
             public void visit(RelNode node, int ordinal, RelNode parent) {
                 // System.out.println(node.toString());
                 System.out.println("Visiting " + node.getRelTypeName());
                 super.visit(node, ordinal, parent);
             }
        };
        visitor.go(relNode);
    }

}
