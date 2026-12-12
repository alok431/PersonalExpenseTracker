@echo off
setlocal
set "MYSQL_HOME=C:\tools\mysql-8.4.9-winx64"
set "MYSQL_DATA=C:\tools\mysql-data"

if not exist "%MYSQL_DATA%\mysql" (
  echo Initializing MySQL data directory...
  mkdir "%MYSQL_DATA%" 2>nul
  "%MYSQL_HOME%\bin\mysqld.exe" --initialize-insecure --datadir="%MYSQL_DATA%" --basedir="%MYSQL_HOME%"
)

echo Starting MySQL Server on 127.0.0.1:3306...
"%MYSQL_HOME%\bin\mysqld.exe" --basedir="%MYSQL_HOME%" --datadir="%MYSQL_DATA%" --port=3306 --console
