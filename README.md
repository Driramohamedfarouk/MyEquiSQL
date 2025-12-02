mvn dependency:copy-dependencies -DoutputDirectory=lib

# Test Equivalent queries

mvn package && java -cp lib/*:target/MyEquiSQL-1.0.jar org.example.App "tpch/tpch.schema.sql" "tpch/test_sql.txt" | grep "SMT Result"

# Test Non Equivalent queries

mvn package && java -cp lib/*:target/MyEquiSQL-1.0.jar org.example.App "tpch/tpch.schema.sql" "tpch/test_sql_neq.txt" | grep "SMT Result"
