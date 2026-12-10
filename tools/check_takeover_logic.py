#!/usr/bin/env python3
"""Run actual Kotlin/JUnit task checks without an Android SDK. Requires Java and Python 3."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess
import tempfile
import urllib.request


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--compiler-dir", type=Path,
                        default=Path(tempfile.gettempdir()) / "medclock-kotlin-2.2.10")
    args = parser.parse_args()
    root = Path(__file__).resolve().parents[1]
    args.compiler_dir.mkdir(parents=True, exist_ok=True)
    dependencies = json.loads((root / "tools/takeover-test-dependencies.json").read_text())
    jars = []
    for item in dependencies:
        name = f"{item['name']}-{item['version']}.jar"
        file = args.compiler_dir / name
        if not file.exists():
            path = "/".join([item["group"].replace(".", "/"), item["name"], item["version"], name])
            with urllib.request.urlopen("https://repo.maven.apache.org/maven2/" + path, timeout=60) as response:
                data = response.read()
            if hashlib.sha256(data).hexdigest() != item["sha256"]:
                raise SystemExit(f"Checksum mismatch for {name}")
            file.write_bytes(data)
        if hashlib.sha256(file.read_bytes()).hexdigest() != item["sha256"]:
            raise SystemExit(f"Checksum mismatch for {name}; remove the bad cached file and retry")
        jars.append(str(file.resolve()))

    groups = [
        ("support/GuideLink.kt", "support/GuideLinkTest.kt", "support.GuideLinkTest"),
        ("reminders/DoseOccurrenceTime.kt", "reminders/DoseOccurrenceTimeTest.kt", "reminders.DoseOccurrenceTimeTest"),
        ("appointments/AppointmentRescheduleValidation.kt", "appointments/AppointmentRescheduleValidationTest.kt", "appointments.AppointmentRescheduleValidationTest"),
        ("history/DoseDeadline.kt", "history/DoseDeadlineTest.kt", "history.DoseDeadlineTest"),
    ]
    sources = []
    for production, test, _ in groups:
        sources.extend([str(root / "app/src/main/java/com/example/medclock" / production),
                        str(root / "app/src/test/java/com/example/medclock" / test)])
    classpath = os.pathsep.join(jars)
    with tempfile.TemporaryDirectory(prefix="medclock-takeover-checks-") as output:
        subprocess.run(["java", "-cp", classpath, "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler",
                        "-no-stdlib", "-no-reflect", "-jvm-target", "11", "-classpath", classpath,
                        "-d", output, *sources], check=True)
        subprocess.run(["java", "-cp", output + os.pathsep + classpath, "org.junit.runner.JUnitCore",
                        *("com.example.medclock." + name for _, _, name in groups)], check=True)
    print("Kotlin/JUnit logic checks passed. Android compilation and device tests are separate checks.")


if __name__ == "__main__":
    main()
