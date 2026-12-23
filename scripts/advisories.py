"""Security advisories of the libraries that ReMoto ships, looked up in https://osv.dev.

    ./mvnw -B compile dependency:list -DincludeScope=runtime -DappendOutput=true \\
        -DoutputFile="$PWD/target/libraries.txt"
    python scripts/advisories.py target/libraries.txt

The libraries of the JARs come from the list that Maven writes, and those of the pages from the names
of the folders of static/vendor. Exits with 1 when a library has an advisory that ACCEPTED does not
name, and with 2 when it cannot tell. The job of .github/workflows/advisories.yml runs it every week.
"""
import json
import re
import sys
import urllib.request
from pathlib import Path

# Advisories that do not reach ReMoto and have no release with the fix yet: identifier -> why.
ACCEPTED: dict[str, str] = {}

VENDOR = Path(__file__).parent.parent / "remoto-web/src/main/resources/static/vendor"
NPM_NAMES = {"htmx": "htmx.org", "uplot": "uplot"}
OSV = "https://api.osv.dev/v1/"


def fetch(path, body=None):
    data = None if body is None else json.dumps(body).encode()
    request = urllib.request.Request(OSV + path, data, {"Content-Type": "application/json"})
    with urllib.request.urlopen(request, timeout=60) as answer:
        return json.load(answer)


def libraries(maven_list):
    """(ecosystem, name, version) of each library, without the modules of ReMoto."""
    found = set()
    for line in Path(maven_list).read_text(encoding="utf-8").splitlines():
        # group:artifact:type[:classifier]:version:scope, and then the name of the module
        match = re.match(r"\s+([\w.-]+):([\w.-]+):[\w.-]+(?::[\w.-]+)?:([\w.-]+):(?:compile|runtime)\b", line)
        if match and match[1] != "br.remoto":
            found.add(("Maven", f"{match[1]}:{match[2]}", match[3]))
    if not found:
        raise ValueError(f"no library in {maven_list}")
    for folder in sorted(VENDOR.iterdir()):
        name, version = folder.name.rsplit("-", 1)
        found.add(("npm", NPM_NAMES[name], version))
    return sorted(found)


def main(maven_list):
    shipped = libraries(maven_list)
    answers = fetch("querybatch", {"queries": [
        {"package": {"ecosystem": ecosystem, "name": name}, "version": version}
        for ecosystem, name, version in shipped]})["results"]
    left = 0
    for (_, name, version), answer in zip(shipped, answers, strict=True):
        for found in answer.get("vulns", []):
            advisory = fetch("vulns/" + found["id"])
            ids = [advisory["id"], *advisory.get("aliases", [])]
            why = next((ACCEPTED[i] for i in ids if i in ACCEPTED), None)
            fixed = sorted({event["fixed"] for affected in advisory.get("affected", [])
                            if affected.get("package", {}).get("name") == name
                            for versions in affected.get("ranges", [])
                            for event in versions.get("events", []) if "fixed" in event})
            print(f"{name} {version}: {' '.join(ids)}\n  {advisory.get('summary', '')}\n"
                  f"  fixed in: {', '.join(fixed) or 'no release yet'}\n  https://osv.dev/vulnerability/{ids[0]}"
                  + (f"\n  accepted: {why}" if why else ""))
            left += why is None
    print(f"{len(shipped)} libraries, {left} advisories to deal with")
    return 1 if left else 0


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    try:
        sys.exit(main(sys.argv[1]))
    except (OSError, ValueError, KeyError) as error:
        print(f"cannot tell: {error!r}", file=sys.stderr)
        sys.exit(2)
