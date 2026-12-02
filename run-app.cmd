@echo off
rem Start the Spring Boot application with the portable JDK in .tools.
rem Extra arguments are passed to the application, e.g.:
rem   run-app.cmd --spring.profiles.active=shell
rem   run-app.cmd --server.port=8081
setlocal

set "ROOT=%~dp0"
if "%ROOT:~-1%"=="\" set "ROOT=%ROOT:~0,-1%"

set "JAVA_HOME="
for /d %%D in ("%ROOT%\.tools\jdk\jdk-*") do set "JAVA_HOME=%%~fD"
if not defined JAVA_HOME (
    echo [run-app] Portable JDK not found under "%ROOT%\.tools\jdk".
    echo [run-app] Recreate it as described in the setup notes.
    exit /b 1
)

set "JAR="
for /f "delims=" %%F in ('dir /b /o-d "%ROOT%\sims\target\inventory-management-system-*.jar" 2^>nul') do if not defined JAR set "JAR=%ROOT%\sims\target\%%F"
if not defined JAR (
    echo [run-app] No application jar found in "%ROOT%\sims\target".
    echo [run-app] Run build-app.cmd first.
    exit /b 1
)

cd /d "%ROOT%\sims"
echo [run-app] JAVA_HOME=%JAVA_HOME%
echo [run-app] Starting %JAR%
"%JAVA_HOME%\bin\java.exe" -jar "%JAR%" %*
exit /b %ERRORLEVEL%
