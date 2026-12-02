@echo off
rem Build the Spring Boot application using the portable JDK and Maven in .tools.
rem Any extra arguments are passed to Maven (default: -DskipTests package).
setlocal

set "ROOT=%~dp0"
if "%ROOT:~-1%"=="\" set "ROOT=%ROOT:~0,-1%"

set "JAVA_HOME="
for /d %%D in ("%ROOT%\.tools\jdk\jdk-*") do set "JAVA_HOME=%%~fD"
if not defined JAVA_HOME (
    echo [build-app] Portable JDK not found under "%ROOT%\.tools\jdk".
    echo [build-app] Recreate it as described in the setup notes.
    exit /b 1
)

set "MAVEN_HOME=%ROOT%\.tools\apache-maven-3.9.9"
if not exist "%MAVEN_HOME%\bin\mvn.cmd" (
    echo [build-app] Portable Maven not found under "%MAVEN_HOME%".
    exit /b 1
)

set "PATH=%JAVA_HOME%\bin;%PATH%"
set "MAVEN_ARGS=%*"
if "%MAVEN_ARGS%"=="" set "MAVEN_ARGS=-DskipTests package"

cd /d "%ROOT%\sims"
echo [build-app] JAVA_HOME=%JAVA_HOME%
echo [build-app] Maven arguments: %MAVEN_ARGS%
call "%MAVEN_HOME%\bin\mvn.cmd" -B -s "%ROOT%\.tools\settings.xml" %MAVEN_ARGS%
exit /b %ERRORLEVEL%
