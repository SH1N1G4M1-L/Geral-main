@echo off
set H2_JAR=h2.jar
set H2_URL=https://repo1.maven.org/maven2/com/h2database/h2/2.2.220/h2-2.2.220.jar

if not exist %H2_JAR% (
  echo Baixando H2...
  powershell -Command "iwr -OutFile %H2_JAR% %H2_URL%"
)

echo Compilando...
javac -d out -cp %H2_JAR% simple-server\src\com\example\feira\SimpleServerH2.java

echo Executando...
java -cp out;%H2_JAR% com.example.feira.SimpleServerH2
pause
