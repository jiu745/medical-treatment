@echo off
setlocal

set SERVER_PORT=%SERVER_PORT%
if "%SERVER_PORT%"=="" set SERVER_PORT=3001

set MYSQL_HOST=%MYSQL_HOST%
if "%MYSQL_HOST%"=="" set MYSQL_HOST=127.0.0.1

set MYSQL_PORT=%MYSQL_PORT%
if "%MYSQL_PORT%"=="" set MYSQL_PORT=3306

set MYSQL_DATABASE=%MYSQL_DATABASE%
if "%MYSQL_DATABASE%"=="" set MYSQL_DATABASE=medical_insurance_center

set MYSQL_USER=%MYSQL_USER%
if "%MYSQL_USER%"=="" set MYSQL_USER=root

set MYSQL_PASSWORD=%MYSQL_PASSWORD%
if "%MYSQL_PASSWORD%"=="" set MYSQL_PASSWORD=123456

if not exist target\medical-insurance-springboot-1.0.0.jar (
  call mvn clean package -DskipTests
  if errorlevel 1 exit /b 1
)

java -jar target\medical-insurance-springboot-1.0.0.jar
endlocal
