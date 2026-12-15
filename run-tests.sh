#!/usr/bin/env bash
# Compiles StudyMuse and runs the JUnit 4 test suite with the plain JDK (no Maven needed).
# Downloads junit-4.13.2 and hamcrest-core-1.3 into lib/ on the first run.
set -e
cd "$(dirname "$0")"
mkdir -p lib
for jar in junit/junit/4.13.2/junit-4.13.2.jar org/hamcrest/hamcrest-core/1.3/hamcrest-core-1.3.jar; do
  name=$(basename "$jar")
  [ -f "lib/$name" ] || curl -fsSL -o "lib/$name" "https://repo1.maven.org/maven2/$jar"
done
rm -rf out-test && mkdir -p out-test
javac --release 17 -encoding UTF-8 -cp "lib/*" -d out-test $(find src/main/java src/test/java -name "*.java")
classes=$(cd src/test/java && find . -name "*Test.java" | sed 's|^\./||; s|\.java$||; s|/|.|g' | sort)
java -cp "out-test:lib/*" org.junit.runner.JUnitCore $classes
