#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Builds `runtime.dex` from the Java code in `src`, which is ours.

Needs a JDK (21 was used) and `d8` from the Android build tools. Without them only `--check` works: it tells
whether the committed file belongs to the committed code.

    python3 crates/petrel-dex/runtime/rebuild.py [--check | --classes FOLDER]

With `--classes` the compiled classes go to a folder as well, for the tests.
"""
import hashlib
import os
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
LICENSE = "// SPDX-License-Identifier: GPL-3.0-or-later\n"


def sources():
    return sorted([*(HERE / "src").rglob("*.java"), HERE / "exceptions.txt"])


def fingerprint():
    """The code and what was made of it, in one line each."""
    code = hashlib.sha256()
    for path in sources():
        code.update(str(path.relative_to(HERE)).encode() + b"\0" + path.read_bytes() + b"\0")
    made = hashlib.sha256((HERE / "runtime.dex").read_bytes())
    return f"{code.hexdigest()}  src\n{made.hexdigest()}  runtime.dex\n"


def exceptions(out):
    """Writes the classes of all exceptions that are nothing but a name."""
    for line in (HERE / "exceptions.txt").read_text().splitlines():
        if not line or line.startswith("#"):
            continue
        name, parent = line.split()
        package, _, short = name.rpartition(".")
        path = out / (name.replace(".", "/") + ".java")
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(
            f"{LICENSE}package {package};\n\npublic class {short} extends {parent} {{\n"
            f"    public {short}() {{}}\n"
            f"    public {short}(String message) {{ super(message); }}\n"
            f"    public {short}(String message, Throwable cause) {{ super(message); initCause(cause); }}\n"
            f"    public {short}(Throwable cause) {{\n"
            f"        super(cause == null ? null : cause.toString());\n"
            f"        initCause(cause);\n    }}\n}}\n"
        )


def buffer(out):
    """`StringBuffer` is `StringBuilder` with another name."""
    text = (HERE / "src/java/lang/StringBuilder.java").read_text()
    text = text.split("// Not in StringBuffer")[0].rstrip() + "\n}\n" if "// Not in StringBuffer" in text else text
    path = out / "java/lang/StringBuffer.java"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text.replace("StringBuilder", "\0").replace("StringBuffer", "StringBuilder").replace("\0", "StringBuffer"))


def build(keep):
    java = Path(os.environ.get("JAVA_HOME", "/usr/lib/jvm/default"))
    with tempfile.TemporaryDirectory() as folder:
        work = Path(folder)
        shutil.copytree(HERE / "src", work / "src")
        exceptions(work / "src")
        buffer(work / "src")
        files = sorted(str(path) for path in (work / "src").rglob("*.java"))
        (work / "files").write_text("\n".join(files))
        subprocess.run(
            ["javac", "-nowarn", "-g:none", "-encoding", "UTF-8", "-Xmaxerrs", "400", "-Xlint:none"]
            # With nothing to start from, the compiler finds every class that is missing here.
            + ["-source", "8", "-target", "8", "-bootclasspath", str(work / "none")]
            + ["-d", str(work / "classes"), f"@{work / 'files'}"],
            check=True,
        )
        if keep:
            shutil.copytree(work / "classes", keep)
        shutil.rmtree(work / "classes/java/lang/invoke")
        # The numbers of Android's resources are in the code that uses them.
        for path in (work / "classes/android").glob("R*.class"):
            path.unlink()
        classes = sorted(str(path) for path in (work / "classes").rglob("*.class"))
        (work / "classes.txt").write_text("\n".join(classes))
        subprocess.run(
            ["d8", "--release", "--min-api", "34", "--lib", str(java), "--output", folder, f"@{work / 'classes.txt'}"],
            check=True,
        )
        shutil.copyfile(work / "classes.dex", HERE / "runtime.dex")


if __name__ == "__main__":
    if "--check" not in sys.argv[1:]:
        build(sys.argv[2] if sys.argv[1:2] == ["--classes"] else None)
        (HERE / "SHA256SUMS").write_text(fingerprint())
    elif (HERE / "SHA256SUMS").read_text() != fingerprint():
        sys.exit("runtime.dex does not belong to this code: run runtime/rebuild.py")
