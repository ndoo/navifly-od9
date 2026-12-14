#!/usr/bin/env python3
"""Add the newer config_packages columns to a Play services phenotype.db.

usage: phenotype_columns.py <phenotype.db>   (see docs/modifications/play-services-loop.md)
"""
import sqlite3
import sys

COLUMNS = [
    ("experiment_state_id", "INTEGER NOT NULL DEFAULT -1"),
    ("flags_content", "BLOB"),
    ("experiment_token", "BLOB"),
    ("server_token", "TEXT NOT NULL DEFAULT ''"),
    ("serving_version", "INTEGER NOT NULL DEFAULT 0"),
]


def main(path):
    con = sqlite3.connect(path)
    have = {row[1] for row in con.execute("PRAGMA table_info(config_packages)")}
    if "committed_experiment_state_id" not in have:
        sys.exit(f"{path}: config_packages has no committed_experiment_state_id column")
    added = [name for name, _ in COLUMNS if name not in have]
    for name, decl in COLUMNS:
        if name in added:
            con.execute(f"ALTER TABLE config_packages ADD COLUMN {name} {decl}")
    con.execute("UPDATE config_packages"
                " SET experiment_state_id = IFNULL(committed_experiment_state_id, -1)")
    con.commit()
    con.execute("PRAGMA wal_checkpoint(TRUNCATE)")
    check = con.execute("PRAGMA integrity_check").fetchone()[0]
    rows = con.execute("SELECT COUNT(*) FROM config_packages").fetchone()[0]
    con.close()
    if check != "ok":
        sys.exit(f"{path}: integrity check failed: {check}")
    print(f"{path}: added {', '.join(added) or 'nothing'}; {rows} config packages")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__.strip())
    main(sys.argv[1])
