#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
OUT_DIR="${ROOT_DIR}/build/test-classes"

rm -rf "${OUT_DIR}"
mkdir -p "${OUT_DIR}"

javac -source 8 -target 8 -d "${OUT_DIR}" \
    "${ROOT_DIR}/app/src/main/java/com/quantumcodeguild/clockcalendar/TimeZoneEntry.java" \
    "${ROOT_DIR}/app/src/main/java/com/quantumcodeguild/clockcalendar/ClockFormatter.java" \
    "${ROOT_DIR}/app/src/main/java/com/quantumcodeguild/clockcalendar/CalendarMonthBuilder.java" \
    "${ROOT_DIR}/app/src/test/java/com/quantumcodeguild/clockcalendar/TestRunner.java" \
    "${ROOT_DIR}/app/src/test/java/com/quantumcodeguild/clockcalendar/TimeZoneEntryTest.java" \
    "${ROOT_DIR}/app/src/test/java/com/quantumcodeguild/clockcalendar/ClockFormatterTest.java" \
    "${ROOT_DIR}/app/src/test/java/com/quantumcodeguild/clockcalendar/CalendarMonthBuilderTest.java"

java -cp "${OUT_DIR}" com.quantumcodeguild.clockcalendar.TestRunner
