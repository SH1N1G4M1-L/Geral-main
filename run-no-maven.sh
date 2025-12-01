#!/usr/bin/env bash
set -e
H2_JAR="h2.jar"
H2_URL="https://repo1.maven.org/maven2/com/h2database/h2/2.2.220/h2-2.2.220.jar"

# baixa h2 se não existir
if [ ! -f "$H2_JAR" ]; then
  echo "Baixando H2..."
  curl -L -o "$H2_JAR" "$H2_URL"
fi

echo "Compilando..."
javac -d out -cp "$H2_JAR" simple-server/src/com/example/feira/SimpleServerH2.java

echo "Executando..."
java -cp out:"$H2_JAR" com.example.feira.SimpleServerH2
