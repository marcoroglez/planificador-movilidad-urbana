@echo off
powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File "%~dp0ejecutar.ps1" %*
exit /b %ERRORLEVEL%
