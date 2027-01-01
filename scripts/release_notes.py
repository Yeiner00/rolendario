"""Build GitHub release notes from the tagged Android version and changelog."""

import re
import sys
from pathlib import Path


def release_notes(tag, gradle, changelog):
    if not re.fullmatch(r"v[0-9]+\.[0-9]+(?:\.[0-9]+)?", tag):
        raise ValueError("Se esperaba una etiqueta vX.Y o vX.Y.Z")
    version = tag[1:]
    if re.findall(r'^\s*versionName\s*=\s*"([^"]+)"', gradle, re.M) != [version]:
        raise ValueError("La etiqueta no coincide con versionName")

    sections = re.split(r"^##[ \t]+", changelog, flags=re.M)[1:]
    entries = []
    for section in sections:
        heading, _, body = section.partition("\n")
        if heading.strip() == version or heading.startswith(f"[{version}]("):
            entries.append(body.strip())
    if len(entries) != 1 or not entries[0]:
        raise ValueError(f"Se necesita una entrada única con novedades para {version}")

    return (
        "[Google Play](https://play.google.com/store/apps/details?id=io.github.yeiner00.rolendario)"
        " · [Sitio web](https://yeiner00.github.io/rolendario/)"
        " · [Website](https://yeiner00.github.io/rolendario/en/)\n\n"
        + entries[0]
    )


if __name__ == "__main__":
    print(release_notes(
        sys.argv[1],
        Path("app/build.gradle.kts").read_text(encoding="utf-8"),
        Path("CHANGELOG.md").read_text(encoding="utf-8"),
    ))
