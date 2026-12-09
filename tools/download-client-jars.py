"""Downloads Mojang's official client jars for linkCheck.

Usage: python3 tools/download-client-jars.py <folder> 26.1 26.1.1 26.1.2 26.2 26.3 26.4
Saves <folder>/<version>.jar for each version.
"""
import json
import os
import sys
import urllib.request

folder, versions = sys.argv[1], sys.argv[2:]
os.makedirs(folder, exist_ok=True)
manifest = json.load(urllib.request.urlopen("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"))
urls = {v["id"]: v["url"] for v in manifest["versions"]}
for version in versions:
    details = json.load(urllib.request.urlopen(urls[version]))
    target = os.path.join(folder, version + ".jar")
    if not os.path.exists(target):
        urllib.request.urlretrieve(details["downloads"]["client"]["url"], target)
    print(version, "->", target)
