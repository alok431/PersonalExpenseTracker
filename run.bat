@echo off
setlocal
cd /d "%~dp0"

set "JAVA_HOME=C:\tools\jdk-17.0.21.1+2"
set "MYSQL_HOME=C:\tools\mysql-8.4.9-winx64"
set "PATH=%JAVA_HOME%\bin;%MYSQL_HOME%\bin;%PATH%"

if not exist out mkdir out
dir /s /b src\*.java > sources.txt
javac -encoding UTF-8 -cp "lib\mysql-connector-j-8.4.0.jar" -d out @sources.txt
del sources.txt
if errorlevel 1 (
  echo Compilation failed!
  pause
  exit /b 1
)

echo Starting Personal Expense ^& Budget Tracker...
java -cp "out;lib\mysql-connector-j-8.4.0.jar" com.expense.server.ExpenseServer
pause
