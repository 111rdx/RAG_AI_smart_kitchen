@echo off
setlocal
powershell.exe -NoLogo -NoProfile -ExecutionPolicy Bypass -File "%~dp0start-middleware.ps1" %*
set "MIDDLEWARE_EXIT_CODE=%ERRORLEVEL%"
if not "%MIDDLEWARE_EXIT_CODE%"=="0" pause
exit /b %MIDDLEWARE_EXIT_CODE%
