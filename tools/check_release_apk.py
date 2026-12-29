#!/usr/bin/env python3
"""Checks the built release APK (ASV-683): what only the merged, packaged manifest and resources can show.

Run from the repository root after `./gradlew assembleRelease`:
    python3 tools/check_release_apk.py [path/to.apk]

Uses `aapt2` from the newest build tools under $ANDROID_HOME.
"""
import os
import re
import subprocess
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
OUTPUT = ROOT / "app/build/outputs/apk/release"
PACKAGE = "com.pickledgames.stardewvalleyguide"
VERSION_CODE = "1000"
VERSION_NAME = "10.0.0"
# Google Play takes no update below this target (ASV-706).
MINIMUM_TARGET_SDK = 36

ALIAS = f"{PACKAGE}.activities.SplashActivity"
SHELL = f"{PACKAGE}.ui.shell.ShellActivity"
RECEIVERS = [f"{PACKAGE}.widgets.{name}WidgetReceiver" for name in ("Birthdays", "Locator", "Perfection")]
REMINDER_ALARM = f"{PACKAGE}.reminders.ReminderAlarmReceiver"
REMINDER_RESCHEDULE = f"{PACKAGE}.reminders.ReminderRescheduleReceiver"
# What the system sends that must schedule the reminders again.
RESCHEDULE_ACTIONS = {
    "android.intent.action.BOOT_COMPLETED",
    "android.intent.action.MY_PACKAGE_REPLACED",
    "android.intent.action.TIMEZONE_CHANGED",
    "android.intent.action.TIME_SET",
}
# The app's own components another app may start: the launcher, the shell (its `stardewguide` links) and the three
# widget receivers, which the home screen's widget host updates.
EXPORTED = {ALIAS, SHELL, *RECEIVERS}
# Firebase is in the app only to prove where feedback comes from (ASV-713). This provider would start it with the app.
FIREBASE_START = "com.google.firebase.provider.FirebaseInitProvider"
# Firebase libraries that report on their own, such as each screen's name. None may be in the app.
REPORTING_CLASSES = [b"Lcom/google/firebase/analytics/FirebaseAnalytics;", b"Lcom/google/firebase/crashlytics/FirebaseCrashlytics;",
                     b"Lcom/google/firebase/perf/FirebasePerformance;"]
APP_CHECK_CLASS = b"Lcom/google/firebase/appcheck/FirebaseAppCheck;"


class Element:
    def __init__(self, tag):
        self.tag = tag
        self.attributes = {}
        self.children = []

    def find(self, tag):
        return [child for child in self.children if child.tag == tag]

    @property
    def name(self):
        return self.attributes.get("name", "")


def aapt2():
    home = os.environ.get("ANDROID_HOME")
    if not home:
        sys.exit("ANDROID_HOME is not set")
    versions = sorted(
        Path(home, "build-tools").glob("*/aapt2"),
        key=lambda tool: [int(part) for part in re.findall(r"\d+", tool.parent.name)],
    )
    if not versions:
        sys.exit(f"no aapt2 under {home}/build-tools")
    return str(versions[-1])


def dump(*arguments):
    return subprocess.run([aapt2(), "dump", *arguments], check=True, capture_output=True, text=True).stdout


def parse_manifest(text):
    """The tree of `aapt2 dump xmltree`: `E:` lines are elements and `A:` lines their attributes, nested by indent."""
    root = Element("")
    stack = [(-1, root)]
    for line in text.splitlines():
        indent = len(line) - len(line.lstrip())
        body = line.strip()
        if body.startswith("E: "):
            element = Element(body[3:].split(" ")[0])
            while stack[-1][0] >= indent:
                stack.pop()
            stack[-1][1].children.append(element)
            stack.append((indent, element))
        elif body.startswith("A: "):
            match = re.match(r"A: (?:\S*:)?([A-Za-z]+)(?:\(0x[0-9a-f]+\))?=(.*)", body)
            if match:
                value = match.group(2)
                quoted = re.match(r'"([^"]*)"', value)
                stack[-1][1].attributes[match.group(1)] = quoted.group(1) if quoted else value.split(" ")[0]
    return root


def bool_resources(text):
    """Resource id to the default configuration's value, for every boolean in `aapt2 dump resources`."""
    values = {}
    current = None
    for line in text.splitlines():
        header = re.match(r"\s*resource (0x[0-9a-f]+) (\S+)", line)
        if header:
            current = header.group(1) if re.search(r"(^|:)bool/", header.group(2)) else None
            continue
        value = re.match(r"\s*\(\) (true|false)\b", line)
        if current and value:
            values[current] = value.group(1)
    return values


def resolve(value, booleans):
    return booleans.get(value[1:], value) if value.startswith("@") else value


def filters(component):
    """Each intent filter as (actions, categories, schemes)."""
    return [
        (
            {action.name for action in intent.find("action")},
            {category.name for category in intent.find("category")},
            {data.attributes["scheme"] for data in intent.find("data") if "scheme" in data.attributes},
        )
        for intent in component.find("intent-filter")
    ]


def main():
    if len(sys.argv) > 1:
        apk = Path(sys.argv[1])
    else:
        built = sorted(OUTPUT.glob("*.apk"), key=lambda path: path.stat().st_mtime)
        if not built:
            sys.exit(f"no APK under {OUTPUT}: run ./gradlew assembleRelease")
        apk = built[-1]

    tree = parse_manifest(dump("xmltree", "--file", "AndroidManifest.xml", str(apk)))
    booleans = bool_resources(dump("resources", str(apk)))
    manifest = tree.find("manifest")[0]
    application = manifest.find("application")[0]
    components = [
        child for child in application.children
        if child.tag in ("activity", "activity-alias", "receiver", "service", "provider")
    ]
    by_name = {component.name: component for component in components}
    errors = []

    def check(condition, message):
        if not condition:
            errors.append(message)

    check(manifest.attributes.get("package") == PACKAGE, f"package is {manifest.attributes.get('package')}")
    check(
        manifest.attributes.get("versionCode") == VERSION_CODE,
        f"versionCode is {manifest.attributes.get('versionCode')}, not {VERSION_CODE}",
    )
    check(
        manifest.attributes.get("versionName") == VERSION_NAME,
        f"versionName is {manifest.attributes.get('versionName')}, not {VERSION_NAME}",
    )
    target = [int(sdk.attributes.get("targetSdkVersion", "0"), 0) for sdk in manifest.find("uses-sdk")]
    check(
        target != [] and target[0] >= MINIMUM_TARGET_SDK,
        f"targetSdkVersion is {target}, below {MINIMUM_TARGET_SDK}",
    )
    check(application.attributes.get("debuggable") != "true", "the release APK is debuggable")
    check("localeConfig" in application.attributes, "the application declares no localeConfig")

    launchers = [
        component.name for component in components
        if any("android.intent.category.LAUNCHER" in categories for _, categories, _ in filters(component))
    ]
    check(launchers == [ALIAS], f"the launcher entries are {launchers}, not only {ALIAS}")
    alias = by_name.get(ALIAS)
    check(alias is not None and alias.tag == "activity-alias", f"{ALIAS} is not an activity alias")
    if alias is not None:
        check(alias.attributes.get("targetActivity") == SHELL, f"the alias does not target {SHELL}")
        check(alias.attributes.get("exported") == "true", "the launcher alias is not exported")

    shell = by_name.get(SHELL)
    check(shell is not None, f"{SHELL} is not declared")
    if shell is not None:
        check(
            any(
                "android.intent.action.VIEW" in actions
                and "android.intent.category.DEFAULT" in categories
                and "android.intent.category.BROWSABLE" not in categories
                and "stardewguide" in schemes
                for actions, categories, schemes in filters(shell)
            ),
            "the shell has no stardewguide VIEW filter (DEFAULT, not BROWSABLE)",
        )

    reschedule = by_name.get(REMINDER_RESCHEDULE)
    if reschedule is not None:
        heard = set().union(*(actions for actions, _, _ in filters(reschedule)))
        check(heard >= RESCHEDULE_ACTIONS, f"{REMINDER_RESCHEDULE} does not hear {sorted(RESCHEDULE_ACTIONS - heard)}")

    for name in [*RECEIVERS, REMINDER_ALARM, REMINDER_RESCHEDULE]:
        receiver = by_name.get(name)
        check(receiver is not None, f"{name} is not declared")
        if receiver is not None:
            enabled = resolve(receiver.attributes.get("enabled", "true"), booleans)
            check(enabled in ("true", "0xffffffff"), f"{name} is not enabled ({enabled})")

    check(
        not [component.name for component in components if "DesignSystemCatalog" in component.name],
        "the debug design-system catalog is in the release APK",
    )
    check(FIREBASE_START not in by_name, "Firebase starts with the app: FirebaseInitProvider is declared")
    with zipfile.ZipFile(apk) as archive:
        code = [archive.read(name) for name in archive.namelist() if re.fullmatch(r"classes\d*\.dex", name)]
    for name in REPORTING_CLASSES:
        check(not any(name in dex for dex in code), f"{name.decode()} is in the release APK")
    check(any(APP_CHECK_CLASS in dex for dex in code), "App Check is not in the release APK, so feedback cannot be sent")
    exported = {
        component.name for component in components
        if component.name.startswith(PACKAGE + ".") and component.attributes.get("exported") == "true"
    }
    check(
        exported == EXPORTED,
        f"the app's exported components differ: extra {sorted(exported - EXPORTED)}, "
        f"missing {sorted(EXPORTED - exported)}",
    )

    if errors:
        print(f"{apk}: {len(errors)} problem(s)")
        for error in errors:
            print(f"  - {error}")
        sys.exit(1)
    print(f"{apk}: release checks passed")


if __name__ == "__main__":
    main()
