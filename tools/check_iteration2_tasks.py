import argparse
from pathlib import Path
import shutil
import subprocess
import tempfile


JSON_COMMIT = "24fafcffebf2f217fe7aa2d60438019893a0a509"
ROOT = Path(__file__).resolve().parents[1]


def run():
    parser = argparse.ArgumentParser()
    parser.add_argument("--json-source", type=Path)
    args = parser.parse_args()
    java = shutil.which("java")
    if java is None:
        raise SystemExit("A JDK with java and jdk.compiler is required.")
    with tempfile.TemporaryDirectory(prefix="medclock-task-checks-") as folder:
        temporary = Path(folder)
        source = args.json_source
        if source is None:
            source = temporary / "json"
            subprocess.run(["git", "init", "-q", str(source)], check=True)
            subprocess.run(["git", "-C", str(source), "remote", "add", "origin",
                            "https://github.com/stleary/JSON-java.git"], check=True)
            subprocess.run(["git", "-C", str(source), "fetch", "--depth", "1", "origin", JSON_COMMIT], check=True)
            subprocess.run(["git", "-C", str(source), "checkout", "--detach", "FETCH_HEAD"], check=True)
        actual = subprocess.check_output(["git", "-C", str(source), "rev-parse", "HEAD"], text=True).strip()
        if actual != JSON_COMMIT:
            raise SystemExit("The JSON test dependency must match the pinned commit.")
        classes = temporary / "classes"
        classes.mkdir()
        package = ROOT / "app/src/main/java/com/example/medclock/iteration2"
        sources = sorted((source / "src/main/java").rglob("*.java"))
        sources += [package / name for name in (
            "MedicationSupplySchedule.java", "LowSupplyMessage.java", "AppointmentScheduleUpdate.java",
            "DoseHistoryUpdate.java")]
        checks = sorted((ROOT / "app/src/test/java/com/example/medclock/iteration2").glob("*Checks.java"))
        sources += checks
        subprocess.run([java, "--module", "jdk.compiler/com.sun.tools.javac.Main", "-source", "11", "-target", "11",
                        "-d", str(classes), *map(str, sources)], check=True)
        for check in checks:
            subprocess.run([java, "-cp", str(classes), "com.example.medclock.iteration2." + check.stem], check=True)


if __name__ == "__main__":
    run()
