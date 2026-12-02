@echo off
rem ===========================================================================
rem  install-docker.cmd - install Docker Desktop with the WSL 2 backend
rem
rem  RUN THIS SCRIPT AS ADMINISTRATOR (right-click -> "Run as administrator").
rem
rem  It is safe to run more than once:
rem    1st run : enables WSL 2 / Virtual Machine Platform and offers a restart
rem    2nd run : (after the restart) installs Docker Desktop
rem
rem  The installer is already downloaded in .tools\.
rem ===========================================================================
setlocal EnableExtensions

rem --- Must be elevated -------------------------------------------------------
net session >nul 2>&1
if errorlevel 1 (
    echo [install-docker] This script must run as Administrator.
    echo [install-docker] Right-click install-docker.cmd and choose
    echo [install-docker] "Run as administrator".
    pause
    exit /b 1
)

set "ROOT=%~dp0"
if "%ROOT:~-1%"=="\" set "ROOT=%ROOT:~0,-1%"
set "INSTALLER=%ROOT%\.tools\DockerDesktopInstaller.exe"

rem --- Already installed? -----------------------------------------------------
if exist "%ProgramFiles%\Docker\Docker\Docker Desktop.exe" (
    echo [install-docker] Docker Desktop is already installed.
    echo [install-docker] Start it from the Start menu and wait for
    echo [install-docker] "Engine running".
    pause
    exit /b 0
)

rem --- Step 1: make sure WSL is installed ------------------------------------
wsl.exe --version >nul 2>&1
if errorlevel 1 (
    echo [install-docker] Installing the Windows Subsystem for Linux...
    wsl.exe --install --no-distribution --web-download
    if errorlevel 1 (
        echo [install-docker] Retrying without --web-download...
        wsl.exe --install --no-distribution
    )
    if errorlevel 1 (
        echo [install-docker] wsl --install failed. Check the messages above.
        echo [install-docker] If it mentions virtualization, enable Intel VT-x
        echo [install-docker] in the BIOS, then run this script again.
        pause
        exit /b 1
    )
)
wsl.exe --set-default-version 2 >nul 2>&1

rem --- Step 2: is a restart still pending to finish enabling WSL 2? ----------
set "REBOOT_NEEDED="
reg query "HKLM\SOFTWARE\Microsoft\Windows\CurrentVersion\Component Based Servicing\RebootPending" >nul 2>&1 && set "REBOOT_NEEDED=1"
if defined REBOOT_NEEDED (
    echo.
    echo [install-docker] Windows needs one restart to finish enabling WSL 2.
    echo [install-docker] After the restart, run this script again and it will
    echo [install-docker] install Docker Desktop.
    echo.
    choice /c YN /n /m "[install-docker] Restart Windows now? [Y/N] "
    if errorlevel 2 (
        echo [install-docker] OK - restart Windows yourself later, then re-run
        echo [install-docker] this script.
        pause
        exit /b 0
    )
    echo [install-docker] Restarting in 10 seconds...
    shutdown.exe /r /t 10 /c "Restarting to finish WSL 2 setup for Docker Desktop"
    exit /b 0
)

rem --- Step 3: install Docker Desktop ----------------------------------------
if not exist "%INSTALLER%" (
    echo [install-docker] Installer not found: %INSTALLER%
    echo [install-docker] Download it again from
    echo [install-docker] https://desktop.docker.com/win/main/amd64/Docker%%20Desktop%%20Installer.exe
    pause
    exit /b 1
)

echo [install-docker] Installing Docker Desktop (this can take several minutes)...
"%INSTALLER%" install --accept-license --backend=wsl-2 --quiet
if errorlevel 1 (
    echo [install-docker] Docker Desktop installation failed.
    pause
    exit /b 1
)

echo.
echo [install-docker] Done. Docker Desktop is installed.
echo [install-docker] Start it from the Start menu (do NOT run it elevated).
echo [install-docker] On first launch:
echo [install-docker]   * accept the service agreement
echo [install-docker]   * you can choose "Continue without signing in"
echo [install-docker]   * wait until the status says "Engine running"
echo.
echo [install-docker] Then verify in a normal terminal with:  docker version
pause
exit /b 0
