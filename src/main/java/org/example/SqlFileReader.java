package org.example;

import java.nio.file.*;
import java.io.IOException;
import java.util.*;

public class SqlFileReader {
    public static List<String> readSqlStatements(String path) throws IOException {
        String content = Files.readString(Paths.get(path));
        // Split on semicolons, trim whitespace, and filter out empties
        List<String> statements = new ArrayList<>();
        for (String stmt : content.split(";")) {
            String trimmed = stmt.trim();
            if (!trimmed.isEmpty()) {
                statements.add(trimmed);
            }
        }
        return statements;
    }
}
