@echo off
REM Compiles StudyMuse and runs the JUnit 4 test suite with the plain JDK (no Maven needed).
REM Downloads junit-4.13.2 and hamcrest-core-1.3 into lib\ on the first run.
cd /d %~dp0
if not exist lib mkdir lib
if not exist lib\junit-4.13.2.jar curl -fsSL -o lib\junit-4.13.2.jar https://repo1.maven.org/maven2/junit/junit/4.13.2/junit-4.13.2.jar
if not exist lib\hamcrest-core-1.3.jar curl -fsSL -o lib\hamcrest-core-1.3.jar https://repo1.maven.org/maven2/org/hamcrest/hamcrest-core/1.3/hamcrest-core-1.3.jar
if exist out-test rmdir /s /q out-test
mkdir out-test
dir /s /b src\main\java\*.java src\test\java\*.java > test-sources.txt
javac --release 17 -encoding UTF-8 -cp "lib\*" -d out-test @test-sources.txt
if errorlevel 1 exit /b 1
del test-sources.txt
setlocal enabledelayedexpansion
set CLASSES=
for /r src\test\java %%f in (*Test.java) do (
  set p=%%f
  set p=!p:%CD%\src\test\java\=!
  set p=!p:.java=!
  set p=!p:\=.!
  set CLASSES=!CLASSES! !p!
)
java -cp "out-test;lib\*" org.junit.runner.JUnitCore !CLASSES!
