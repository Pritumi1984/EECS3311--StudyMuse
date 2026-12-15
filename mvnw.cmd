@echo off
setlocal
set "MAVEN_VERSION=3.9.9"
set "WRAPPER_DIR=%USERPROFILE%\.m2\wrapper\dists\apache-maven-%MAVEN_VERSION%-bin"
set "MAVEN_HOME=%WRAPPER_DIR%\apache-maven-%MAVEN_VERSION%"
if not exist "%MAVEN_HOME%\bin\mvn.cmd" (
  if not exist "%WRAPPER_DIR%" mkdir "%WRAPPER_DIR%"
  set "ZIP=%TEMP%\apache-maven-%MAVEN_VERSION%.zip"
  powershell -NoProfile -ExecutionPolicy Bypass -Command "$ProgressPreference='SilentlyContinue'; Invoke-WebRequest 'https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/%MAVEN_VERSION%/apache-maven-%MAVEN_VERSION%-bin.zip' -OutFile '%TEMP%\apache-maven-%MAVEN_VERSION%.zip'"
  if errorlevel 1 exit /b 1
  tar -xf "%TEMP%\apache-maven-%MAVEN_VERSION%.zip" -C "%WRAPPER_DIR%"
  if errorlevel 1 exit /b 1
)
"%MAVEN_HOME%\bin\mvn.cmd" %*
exit /b %ERRORLEVEL%
