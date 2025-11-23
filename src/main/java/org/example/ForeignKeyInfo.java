package org.example;

public class ForeignKeyInfo {
    public String myCol;
    public String targetTable;
    public String targetCol;

    public ForeignKeyInfo(String myCol, String targetTable, String targetCol) {
        this.myCol = myCol;
        this.targetTable = targetTable;
        this.targetCol = targetCol;
    }
}