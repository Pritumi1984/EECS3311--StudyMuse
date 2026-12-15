@echo off
REM Runs the JUnit test suite (src/test/java) with the Maven Wrapper.
cd /d %~dp0
call mvnw.cmd test
