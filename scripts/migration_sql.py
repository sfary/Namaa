#!/usr/bin/env python3
"""Prints the CREATE statements Room expects for new tables, as Kotlin string literals.

Usage: python3 scripts/migration_sql.py VERSION TABLE_PREFIX [TABLE_PREFIX...]
Reads app/schemas/.../VERSION.json (exported by Room) so a migration's SQL matches the schema exactly;
MigrationTest then validates the migrated database against that same schema.
"""
import json, pathlib, sys
root = pathlib.Path(__file__).resolve().parent.parent
version, prefixes = sys.argv[1], sys.argv[2:]
schema = json.loads((root / f"app/schemas/com.sfary.namaa.data.db.NamaaDatabase/{version}.json").read_text())
for e in schema["database"]["entities"]:
    if any(e["tableName"].startswith(p) for p in prefixes):
        name = e["tableName"]
        for sql in [e["createSql"]] + [i["createSql"] for i in e.get("indices", [])]:
            print('            "' + sql.replace("${TABLE_NAME}", name).replace('"', '\\"') + '",')
