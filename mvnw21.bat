@echo off
setlocal
set "JAVA_HOME=C:\Program Files\Java\jdk-21.0.11"
set "PATH=%JAVA_HOME%\bin;%PATH%"

if "%~1"=="" (
    call "%~dp0mvnw.cmd" clean test-compile
) else (
    call "%~dp0mvnw.cmd" %*
)
exit /b %ERRORLEVEL%
