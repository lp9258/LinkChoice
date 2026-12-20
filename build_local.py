"""Build a signed APK using Android SDK Build Tools 35.0.0 and a JDK 17+."""
import argparse
import hashlib
import io
from urllib.request import urlopen
import os
import subprocess
import tempfile
import zipfile
from pathlib import Path
from xml.etree import ElementTree as ET


HASHES = {'api': '423484a6e1807e7a423c4b88fcd8176d104318259d91791877fed88fe91479d0', 'service': 'a665e4af4638924047f5d5cb610553e15bc2c0ea2ce64a27afb6dee257ff014c', 'interface': '4e0b76d6050be1d3dc0d35525180ad7d9b60a47fd8d8fe1d18c2bdc840be9ddb'}
KOTLIN = {
    "org.jetbrains.kotlin:kotlin-compiler-embeddable:2.0.21": "9fa8cdd1de0dccffe154c997d423ec6b5f53cd6d9177e3a77a9b0de03fb1bc81",
    "org.jetbrains.kotlin:kotlin-stdlib:2.0.21": "f31cc53f105a7e48c093683bbd5437561d1233920513774b470805641bedbc09",
    "org.jetbrains.kotlin:kotlin-script-runtime:2.0.21": "9c111f8d08ade455566272d561921adc2b2cb6b7a4ccee38d9829c5e3a1ca6a3",
    "org.jetbrains.kotlin:kotlin-reflect:1.6.10": "3277ac102ae17aad10a55abec75ff5696c8d109790396434b496e75087854203",
    "org.jetbrains.kotlin:kotlin-daemon-embeddable:2.0.21": "b1a0a73c5022f8dd05a638c6b76b2bd7361818a1f3860ff2644133b1dd2bdb03",
    "org.jetbrains.intellij.deps:trove4j:1.0.20200330": "c5fd725bffab51846bf3c77db1383c60aaaebfe1b7fe2f00d23fe1b7df0a439d",
    "org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm:1.6.4": "c24c8bb27bb320c4a93871501a7e5e0c61607638907b197aef675513d4c820be",
    "org.jetbrains:annotations:13.0": "ace2a10dc8e2d5fd34925ecac03e4988b2c0f851650c94b8cef49ba1bd111478"
}

def compile_kotlin(java, android, main, classes):
    cache = Path(os.environ.get("LINKCHOICE_CACHE", Path.home() / ".cache" / "linkchoice")) / "kotlin-2.0.21"
    cache.mkdir(parents=True, exist_ok=True)
    jars = {}
    for module, checksum in KOTLIN.items():
        group, name, version = module.split(":")
        jar = cache / f"{name}-{version}.jar"
        if jar.is_file():
            data = jar.read_bytes()
        else:
            url = f"https://repo.maven.apache.org/maven2/{group.replace('.', '/')}/{name}/{version}/{jar.name}"
            with urlopen(url, timeout=90) as response:
                data = response.read()
        if hashlib.sha256(data).hexdigest() != checksum:
            raise ValueError("Unexpected checksum for " + name)
        if not jar.is_file():
            jar.write_bytes(data)
        jars[name] = jar
    runtime = jars["kotlin-stdlib"]
    run(java, "-cp", os.pathsep.join(map(str, jars.values())), "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler",
        "-no-reflect", "-no-stdlib", "-jvm-target", "17", "-classpath", os.pathsep.join(map(str, [android, runtime])),
        "-d", classes, *sorted((main / "java").rglob("*.kt")))
    return runtime


def library(name, folder):
    cached = Path(os.environ.get("LINKCHOICE_CACHE", Path.home() / ".cache" / "linkchoice")) / "libxposed102" / (name + ".aar")
    if cached.is_file():
        data = cached.read_bytes()
    else:
        url = f"https://repo.maven.apache.org/maven2/io/github/libxposed/{name}/102.0.0/{name}-102.0.0.aar"
        with urlopen(url, timeout=25) as response:
            data = response.read()
    if hashlib.sha256(data).hexdigest() != HASHES[name]:
        raise ValueError("Unexpected checksum for " + name)
    jar = folder / (name + ".jar")
    with zipfile.ZipFile(io.BytesIO(data)) as aar:
        jar.write_bytes(aar.read("classes.jar"))
    return jar

def run(*args):
    subprocess.run(list(map(str, args)), check=True)


def build(source, android, tools, jdk, key, alias, output):
    if not os.environ.get("LINKCHOICE_KEY_PASSWORD"):
        raise SystemExit("Set LINKCHOICE_KEY_PASSWORD to your keystore password.")
    source = source.resolve()
    main = source / "app" / "src" / "main"
    ext = ".exe" if os.name == "nt" else ""
    # Read the release identity from the same source as Android Studio.
    import re
    gradle = (source / "app/build.gradle").read_text(encoding="utf-8")
    code = re.search(r"(?m)^\s*versionCode\s+(\d+)\s*$", gradle).group(1)
    version = re.search(r"(?m)^\s*versionName\s+'([^']+)'", gradle).group(1)
    java = jdk / "bin" / ("java" + ext)
    javac = jdk / "bin" / ("javac" + ext)
    output.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=output.parent) as tmp:
        work = Path(tmp)
        api, service, ipc = [library(a, work) for a in HASHES]
        manifest = ET.parse(main / "AndroidManifest.xml")
        manifest.getroot().set("package", "io.github.lp9258.linkchoice")
        manifest.write(work / "AndroidManifest.xml", encoding="utf-8", xml_declaration=True)
        aapt = tools / ("aapt2" + ext)
        run(aapt, "compile", "--dir", main / "res", "-o", work / "resources.zip")
        run(aapt, "link", "-I", android, "--manifest", work / "AndroidManifest.xml",
            "--version-code", code, "--version-name", version, "--min-sdk-version", "27",
            "--target-sdk-version", "35", "-A", main / "assets", "-o", work / "base.apk",
            work / "resources.zip")
        classes = work / "classes"
        classes.mkdir()
        runtime = compile_kotlin(java, android, main, classes)
        cp = os.pathsep.join(map(str,[api, service, ipc, android, classes, runtime]))
        run(javac, "-encoding", "UTF-8", "--release", "17", "-cp", cp, "-d", classes,
            *sorted((main / "java").rglob("*.java")))
        with zipfile.ZipFile(work / "classes.jar", "w") as jar:
            for item in classes.rglob("*.class"):
                jar.write(item, item.relative_to(classes).as_posix())
        run(java, "-cp", tools / "lib/d8.jar", "com.android.tools.r8.D8", "--release",
            "--min-api", "27", "--lib", android, "--classpath", api, "--output", work,
            work / "classes.jar", service, ipc, runtime)
        with zipfile.ZipFile(work / "base.apk", "a", zipfile.ZIP_DEFLATED) as apk:
            apk.write(work / "classes.dex", "classes.dex")
            for item in (main / "resources/META-INF/xposed").iterdir():
                apk.write(item, item.relative_to(main / "resources").as_posix())
        run(tools / ("zipalign" + ext), "-f", "4", work / "base.apk", work / "aligned.apk")
        signer = [java, "-jar", tools / "lib/apksigner.jar"]
        run(*signer, "sign", "--ks", key, "--ks-key-alias", alias, "--ks-pass",
            "env:LINKCHOICE_KEY_PASSWORD", "--v4-signing-enabled", "false",
            "--out", output, work / "aligned.apk")
        run(*signer, "verify", "--verbose", output)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ["android-jar", "build-tools", "jdk", "keystore", "output"]:
        parser.add_argument("--" + name, type=Path, required=True)
    parser.add_argument("--alias", default="linkchoice")
    args = parser.parse_args()
    build(Path(__file__).parent, args.android_jar, args.build_tools, args.jdk,
          args.keystore, args.alias, args.output)
