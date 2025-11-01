package org.example;

import org.apache.calcite.rel.RelNode;
import org.apache.calcite.rel.RelVisitor;

public class UexprTransformerVisitor extends RelVisitor {

    public Uexpr tree;

    public void visit(RelNode node, int ordinal, RelNode parent) {
        // Print the node type and some context
        String indent = "  ";
        System.out.println(indent + "- " + node.getRelTypeName());

        // Create the Uexpr tree.

        // Optionally, print more details for certain node types
        switch (node.getRelTypeName()) {
            case "LogicalProject":
                System.out.println(indent + "  Project row type: " + node.getRowType());
                Uexpr uexpr = new UExprUsum(parent);
                break;
            case "LogicalJoin":
                System.out.println(indent + "  Join condition: " + node.getTable());
                break;
            case "LogicalTableScan":
                System.out.println(indent + "  Table: " + node.getTable().getQualifiedName());
                break;
        }

        // Continue traversal
        super.visit(node, ordinal, parent);

    }
}
