@echo off
pushd "%~dp0"
java AnalizadorBD.java %*
set "EXIT_CODE=%ERRORLEVEL%"
popd
exit /b %EXIT_CODE%
