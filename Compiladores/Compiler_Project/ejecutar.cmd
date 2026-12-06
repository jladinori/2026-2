@echo off
pushd "%~dp0"
set "BUILD_DIR=%TEMP%\schema-db-compiler-build"
if not exist "%BUILD_DIR%" mkdir "%BUILD_DIR%"
javac --release 17 -encoding UTF-8 -d "%BUILD_DIR%" AnalizadorBD.java ModeloBD.java Lexer.java Parser.java AnalizadorSemantico.java GeneradorDiagrama.java GeneradorSQL.java InterfazBD.java
if errorlevel 1 (
    popd
    exit /b 1
)
java -cp "%BUILD_DIR%" AnalizadorBD %*
set "EXIT_CODE=%ERRORLEVEL%"
popd
exit /b %EXIT_CODE%
