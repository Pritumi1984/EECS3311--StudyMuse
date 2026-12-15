#!/usr/bin/env bash
# Runs the JUnit test suite (src/test/java) with Maven.
set -e
cd "$(dirname "$0")"
mvn test
