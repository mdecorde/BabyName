#!/usr/bin/env python3

import csv
import io
import json
import pathlib
import urllib.request
import zipfile


ROOT = pathlib.Path(__file__).resolve().parents[1]
ASSETS = ROOT / "app" / "src" / "main" / "assets"
NAME_DB_COMMIT = "6ee263a5d561ec8e585f85e44a9e6ae409c2ab56"
ONOMAVERSE_RELEASE = "v2026.10"


def download(url):
    request = urllib.request.Request(url, headers={"User-Agent": "BabyName-DataImport"})
    with urllib.request.urlopen(request, timeout=60) as response:
        return response.read()


def normalize(name):
    return name.strip().lower()


def parse_name_record(data):
    # The pinned upstream snapshot includes trailing commas and literal newlines in strings.
    text = data.decode("utf-8")
    try:
        return json.loads(text)
    except json.JSONDecodeError:
        repaired = []
        in_string = False
        escaped = False
        index = 0
        while index < len(text):
            char = text[index]
            if in_string:
                repaired.append(char)
                if escaped:
                    escaped = False
                elif char == "\\":
                    escaped = True
                elif char == '"':
                    in_string = False
                index += 1
                continue
            if char == '"':
                in_string = True
            elif char == ",":
                lookahead = index + 1
                while lookahead < len(text) and text[lookahead].isspace():
                    lookahead += 1
                if lookahead < len(text) and text[lookahead] in "}]":
                    index += 1
                    continue
            repaired.append(char)
            index += 1
        return json.loads("".join(repaired), strict=False)


def build_variant_mappings(records, edges):
    canonical_names = {record["name"] for record in records}
    aliases = {alias for record in records for alias in record["aliases"]}
    candidates = {}
    for edge in edges:
        if (
            edge["type"] != "forename"
            or edge["relation"] != "variant"
            or not edge["name_id"].endswith("-fn")
            or not edge["related_id"].endswith("-fn")
        ):
            continue
        left = normalize(edge["name"])
        right = normalize(edge["related_name"])
        for source_name, related_name in ((left, right), (right, left)):
            if related_name in canonical_names:
                candidates.setdefault(source_name, set()).add(related_name)

    return [
        {"name": name, "variantOf": next(iter(targets))}
        for name, targets in sorted(candidates.items())
        if name not in canonical_names and name not in aliases and len(targets) == 1
    ]


def main():
    archive_url = f"https://github.com/bluzi/name-db/archive/{NAME_DB_COMMIT}.zip"
    with zipfile.ZipFile(io.BytesIO(download(archive_url))) as archive:
        collection_paths = sorted(
            path
            for path in archive.namelist()
            if len(path.split("/")) == 3
            and path.split("/")[1] == "collection"
            and path.endswith(".json")
        )
        records = []
        records_by_name = {}
        for path in collection_paths:
            source = parse_name_record(archive.read(path))
            name = normalize(source["name"])
            meaning = (source.get("meaning") or "").strip()
            if not name or not meaning:
                continue
            if name in records_by_name:
                raise ValueError(f"Duplicate canonical name: {name}")
            aliases = sorted(
                {
                    normalize(alias)
                    for alias in (source.get("aliases") or [])
                    if isinstance(alias, str) and normalize(alias) and normalize(alias) != name
                }
            )
            record = {"name": name, "meaning": meaning, "aliases": aliases}
            records.append(record)
            records_by_name[name] = record

    graph_url = (
        "https://github.com/onomaverse/datasets/releases/download/"
        f"{ONOMAVERSE_RELEASE}/name-equivalence.csv"
    )
    graph = csv.DictReader(io.StringIO(download(graph_url).decode("utf-8")))
    variants = build_variant_mappings(records, graph)

    license_text = download(
        f"https://raw.githubusercontent.com/bluzi/name-db/{NAME_DB_COMMIT}/LICENSE"
    ).decode("utf-8")
    if "MIT License" not in license_text or "Copyright (c) 2017 Eliran Pe'er" not in license_text:
        raise ValueError("The pinned name-db license did not match the expected MIT license.")

    source_notice = f"""Name meaning data sources

Name meanings and aliases are from bluzi/name-db, pinned to commit {NAME_DB_COMMIT} (MIT License). The upstream repository's full license and copyright notice are included in NAME_DB_LICENSE.txt. Source: https://github.com/bluzi/name-db

Variant relationships are derived from the Onomaverse Name Equivalence Graph, release {ONOMAVERSE_RELEASE} (CC BY 4.0). Required attribution: Names data from Onomaverse (https://onomaverse.com/datasets), licensed CC BY 4.0. Source: https://github.com/onomaverse/datasets

Only forename-to-forename edges labeled "variant" are used. A variant match is displayed as the linked name's meaning, not asserted as the meaning of the requested spelling. Similar and cultural-equivalent edges are excluded.
"""
    ASSETS.mkdir(parents=True, exist_ok=True)
    (ASSETS / "name_meanings.json").write_text(
        json.dumps(records, ensure_ascii=False, separators=(",", ":")) + "\n",
        encoding="utf-8",
    )
    (ASSETS / "name_meaning_variants.json").write_text(
        json.dumps(variants, ensure_ascii=False, separators=(",", ":")) + "\n",
        encoding="utf-8",
    )
    (ASSETS / "NAME_DB_LICENSE.txt").write_text(license_text, encoding="utf-8")
    (ASSETS / "NAME_DATA_SOURCES.txt").write_text(source_notice, encoding="utf-8")
    print(f"Wrote {len(records)} meaning records and {len(variants)} unique variant mappings.")


if __name__ == "__main__":
    main()
