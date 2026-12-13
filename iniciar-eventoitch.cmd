@echo off
cd /d "%~dp0"
set "SPRING_DATASOURCE_URL="
set "SPRING_DATASOURCE_USERNAME="
set "SPRING_DATASOURCE_PASSWORD="
call mvnw.cmd clean spring-boot:run
