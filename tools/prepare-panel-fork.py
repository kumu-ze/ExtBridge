#!/usr/bin/env python3
"""Stage an isolated build and pin its signer without weakening upstream's checks."""
import os
import re
import shutil
import sys
from pathlib import Path

src, out = map(lambda s: Path(s).resolve(), sys.argv[1:3])
pin = sys.argv[3].lower()
side_by_side = os.environ.get("PANEL_TEST_SIDE_BY_SIDE") == "1"
namespace = "com.kumuze.extbridge.v2" if side_by_side else "com.kumuze.extbridge"
staging_prefix = "konon2_extbridge" if side_by_side else "konon_extbridge"
staging_apk_prefix = "konon2_extb_" if side_by_side else "konon_extb_"
label = "ExtBridge · Konon 测试 2" if side_by_side else "ExtBridge · Konon"
daemon_pattern = namespace.replace(".", "[.]") + "[.]daemon[.]ExtBridge([[:space:]]|$)"
upstream = "e4f67b3012a16633006c64bfc9d5a95c7bdda10826bd729777c2a3066f49117c"
if not re.fullmatch("[0-9a-f]{64}", pin) or pin == upstream:
    raise SystemExit("A separate fork signing certificate is required")
if out.resolve() == src or out.exists() and any(out.iterdir()):
    raise SystemExit("Use a new, empty staging directory")
out.mkdir(parents=True, exist_ok=True)
for name in ("bridge", "helper", "gradle"):
    shutil.copytree(src / name, out / name, ignore=shutil.ignore_patterns(
        "build", ".gradle", ".git", "*.p12", "*.jks", "*.keystore", "assets"))
for name in ("settings.gradle.kts", "build.gradle.kts", "gradle.properties",
             "gradlew", "gradlew.bat", "start_extbridge.sh", "LICENSE","THIRD_PARTY_NOTICES.md"):
    shutil.copy2(src / name, out / name)
# The fork builder supplies JDK 21 explicitly. Avoid resolving an unused JDK
# auto-provisioner in our disposable build; the upstream settings stay intact.
settings = out / "settings.gradle.kts"
settings_text = settings.read_text()
resolver = 'plugins {\n    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"\n}\n\n'
if settings_text.count(resolver) != 1:
    raise SystemExit("Upstream toolchain settings changed; review the fork staging rule")
settings.write_text(settings_text.replace(resolver, "", 1))
for path in out.rglob("*"):
    if not path.is_file() or path.suffix not in {".kt", ".kts", ".java", ".xml", ".pro", ".sh"}:
        continue
    old = path.read_text()
    new = old.replace("com.extbridge.", namespace + ".").replace(upstream, pin)
    new = new.replace("/data/local/tmp/extbridge", "/data/local/tmp/" + staging_prefix)
    new = new.replace("/data/local/tmp/extb_", "/data/local/tmp/" + staging_apk_prefix)
    new = new.replace("app_process.*ExtBridge'", "app_process.*" + daemon_pattern + "'")
    if path.name == "AndroidManifest.xml":
        new = new.replace('android:label="ExtBridge"', f'android:label="{label}"')
    if path.name == "build.gradle.kts" and path.parent.name == "helper":
        new = new.replace('versionName = "3.5.6"', 'versionName = "3.5.6-konon.panel.2"')
        new = new.replace('versionCode = 29', 'versionCode = 30')
    if new != old:
        path.write_text(new)
daemon = (out / "bridge/src/com/extbridge/daemon/ExtBridge.java").read_text()
assert 'EXPECTED_HELPER_CERT_SHA256' in daemon and '"' + pin + '"' in daemon
assert 'getVerifiedHelperUid()' in daemon and 'isTrustedCaller(Binder.getCallingUid())' in daemon
assert namespace + '.helper' in daemon and upstream not in daemon
