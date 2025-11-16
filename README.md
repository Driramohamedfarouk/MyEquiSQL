mvn dependency:copy-dependencies -DoutputDirectory=lib
mvn package && java -cp lib/*:target/MyEquiSQL-1.0.jar org.example.App
