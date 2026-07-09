#!/usr/bin/env python3
"""Verify that every Retrofit endpoint in Android matches docs/api/openapi.json."""

from __future__ import annotations

import json
import pathlib
import re
import sys

RETROFIT_ANN_RE = re.compile(r'@(GET|POST|PUT|PATCH|DELETE|HEAD|OPTIONS)\(\s*"([^"]+)"\s*\)')
PATH_PARAM_RE = re.compile(r"\{[^}]+\}")


def normalize_path(path: str) -> str:
    cleaned = "/" + path.lstrip("/")
    return PATH_PARAM_RE.sub("{}", cleaned)


def load_openapi_routes(spec_path: pathlib.Path) -> set[tuple[str, str]]:
    if not spec_path.is_file():
        raise FileNotFoundError(f"OpenAPI contract file not found: {spec_path}")
    spec = json.loads(spec_path.read_text(encoding="utf-8"))
    routes: set[tuple[str, str]] = set()
    for path, operations in spec.get("paths", {}).items():
        if not isinstance(operations, dict):
            continue
        norm_path = normalize_path(path)
        for method in operations:
            upper = method.upper()
            if upper in {"GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS"}:
                routes.add((upper, norm_path))
    return routes


def load_android_routes(source_files: list[pathlib.Path]) -> list[tuple[str, str, str, int]]:
    discovered: list[tuple[str, str, str, int]] = []
    for file_path in source_files:
        if not file_path.is_file():
            raise FileNotFoundError(f"Android Retrofit source not found: {file_path}")
        for line_no, line in enumerate(file_path.read_text(encoding="utf-8").splitlines(), 1):
            for match in RETROFIT_ANN_RE.finditer(line):
                method, raw_path = match.group(1).upper(), match.group(2)
                discovered.append((method, normalize_path(raw_path), str(file_path), line_no))
    return discovered


def main() -> int:
    root = pathlib.Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else pathlib.Path.cwd().resolve()
    spec_path = root / "docs" / "api" / "openapi.json"
    android_sources = [
        root / "android-app" / "common" / "src" / "data" / "ApiService.kt",
        root / "android-app" / "common" / "src" / "data" / "Network.kt",
    ]

    openapi_routes = load_openapi_routes(spec_path)
    android_routes = load_android_routes(android_sources)

    missing = []
    for method, path, src, line_no in android_routes:
        if (method, path) not in openapi_routes:
            rel_src = pathlib.Path(src).relative_to(root)
            missing.append(f"  - {method} {path} ({rel_src}:{line_no})")

    if missing:
        print(f"FAIL OpenAPI contract mismatch ({len(missing)} Android route(s) missing from docs/api/openapi.json):")
        for item in missing:
            print(item)
        return 1

    print(
        f"OK OpenAPI contract verified: {len(android_routes)} Android Retrofit endpoint(s) matched "
        f"against {len(openapi_routes)} OpenAPI operation(s) in docs/api/openapi.json."
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
