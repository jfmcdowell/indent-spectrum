"""Build a JetBrains update feed from the exact ZIP verified by Gradle."""

import argparse
import hashlib
import io
from pathlib import Path
import re
import shutil
import xml.etree.ElementTree as ET
import zipfile


def descriptor(archive):
    descriptors = []
    with zipfile.ZipFile(archive) as plugin:
        for path in plugin.namelist():
            if not re.fullmatch(r"[^/]+/lib/[^/]+\.jar", path):
                continue
            with zipfile.ZipFile(io.BytesIO(plugin.read(path))) as jar:
                if "META-INF/plugin.xml" in jar.namelist():
                    descriptors.append(ET.fromstring(jar.read("META-INF/plugin.xml")))
    if len(descriptors) != 1:
        raise ValueError(f"Expected one plugin descriptor, found {len(descriptors)}")
    return descriptors[0]


def prepare(archive, repository, tag, output):
    root = descriptor(archive)
    version = root.findtext("version", "")
    if not re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+(?:-preview(?:\.[0-9]+)?)?", version):
        raise ValueError(f"Unsupported plugin version: {version!r}")
    expected = f"v{version}"
    if tag is not None and tag != expected:
        raise ValueError(f"Tag {tag!r} does not match packaged version {expected!r}")
    plugin_id = root.findtext("id")
    if plugin_id != "dev.indentspectrum":
        raise ValueError(f"Unexpected plugin ID: {plugin_id!r}")
    compatibility = root.find("idea-version")
    if compatibility is None or not compatibility.get("since-build"):
        raise ValueError("Missing IDE compatibility information")

    filename = f"indent-spectrum-{version}.zip"
    # Pin the binary to this release even if the IDE caches an older feed.
    url = f"https://github.com/{repository}/releases/download/{expected}/{filename}"
    feed = ET.Element("plugins")
    entry = ET.SubElement(feed, "plugin", id=plugin_id, version=version, url=url)
    ET.SubElement(entry, "idea-version", compatibility.attrib)
    for field in ("name", "vendor", "description", "change-notes"):
        if root.findtext(field):
            ET.SubElement(entry, field).text = root.findtext(field)
    ET.indent(feed)
    output.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(archive, output / filename)
    ET.ElementTree(feed).write(output / "updatePlugins.xml", encoding="utf-8", xml_declaration=True)
    with (output / "SHA256SUMS").open("w", encoding="ascii", newline="\n") as manifest:
        for asset in (filename, "updatePlugins.xml"):
            digest = hashlib.sha256((output / asset).read_bytes()).hexdigest()
            manifest.write(f"{digest}  {asset}\n")
    print(f"Prepared {expected} for {url}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("archive", type=Path)
    parser.add_argument("--repository", required=True)
    parser.add_argument("--tag")
    parser.add_argument("--output", type=Path, default=Path("build/release"))
    args = parser.parse_args()
    prepare(args.archive, args.repository, args.tag, args.output)
