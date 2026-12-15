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
            "--version-code", "49", "--version-name", "1.7", "--min-sdk-version", "27",
            "--target-sdk-version", "35", "-A", main / "assets", "-o", work / "base.apk",
            work / "resources.zip")
        classes = work / "classes"
        classes.mkdir()
        cp = os.pathsep.join(map(str,[api, service, ipc, android]))
        run(javac, "-encoding", "UTF-8", "--release", "17", "-cp", cp, "-d", classes,
            *sorted((main / "java").rglob("*.java")))
        with zipfile.ZipFile(work / "classes.jar", "w") as jar:
            for item in classes.rglob("*.class"):
                jar.write(item, item.relative_to(classes).as_posix())
        run(java, "-cp", tools / "lib/d8.jar", "com.android.tools.r8.D8", "--release",
            "--min-api", "27", "--lib", android, "--classpath", api, "--output", work,
            work / "classes.jar", service, ipc)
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
