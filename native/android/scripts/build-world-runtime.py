#!/usr/bin/env python3
"""Build and collect the Android ARM64 Swift runtime for Gradle."""

import os
from pathlib import Path
import re
import shutil
import subprocess
import sys

project = Path(__file__).resolve().parents[1]
output = Path(sys.argv[1]) / "arm64-v8a"
scratch = Path(sys.argv[2])
ndk_root = Path(os.environ["ANDROID_NDK_HOME"])
swift = Path(os.environ["SWIFT_ANDROID_TOOLCHAIN"]) / "swift"
sdk = Path(os.environ["SWIFT_ANDROID_SDK"])
resources = sdk / "swift-resources" / "usr" / "lib"
static_libraries = resources / "swift_static-aarch64" / "android"
swift_libraries = resources / "swift-aarch64" / "android"
host = next((ndk_root / "toolchains" / "llvm" / "prebuilt").iterdir())
ndk_libraries = host / "sysroot" / "usr" / "lib" / "aarch64-linux-android"
readelf = host / "bin" / "llvm-readelf"
strip = host / "bin" / "llvm-strip"
target = "aarch64-unknown-linux-android28"
product = "StackToSixAndroidRuntime"
build = [
    str(swift), "build", "--package-path", str(project / "engine-probe"),
    "--scratch-path", str(scratch),
    "--swift-sdk", target, "--product", product,
    "-Xlinker", f"-L{static_libraries}",
]
subprocess.run(build, check=True)
binary_dir = Path(subprocess.check_output([*build, "--show-bin-path"], text=True).strip())

# Android supplies these public system libraries. Other dependencies must come
# from the same Swift SDK and NDK used to build the product.
system = {"libandroid.so", "libc.so", "libdl.so", "liblog.so", "libm.so", "libz.so"}
collected = {}
pending = [binary_dir / f"lib{product}.so"]
while pending:
    library = pending.pop()
    if library.name in collected:
        continue
    collected[library.name] = library
    dynamic = subprocess.check_output([readelf, "-d", library], text=True)
    for dependency in re.findall(r"Shared library: \[([^\]]+)\]", dynamic):
        if dependency in system or dependency in collected:
            continue
        path = next((directory / dependency for directory in (swift_libraries, ndk_libraries)
                     if (directory / dependency).is_file()), None)
        if path is None:
            raise RuntimeError(f"Missing Android runtime library {dependency}")
        pending.append(path)

output.mkdir(parents=True, exist_ok=True)
for old in output.glob("*.so"):
    if old.name not in collected:
        old.unlink()
for name, source in collected.items():
    packaged = output / name
    shutil.copyfile(source, packaged)
    subprocess.run([strip, "--strip-debug", packaged], check=True)
print(f"Packaged {len(collected)} Android ARM64 libraries")
