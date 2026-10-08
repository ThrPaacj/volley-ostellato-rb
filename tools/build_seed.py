"""Build `app/src/main/assets/seed.db` for volley-mobile (Session 3).

The bundled seed must satisfy two constraints at once:

1. Room schema validation: `Room.createFromAsset()` refuses a prepackaged
   DB whose schema does not *exactly* match the `@Entity` definitions
   (NOT NULL flags, defaults, named indices). The live `volley/data/volley.db`
   was created by Python `sqlite3` (`INTEGER PRIMARY KEY` without `NOT NULL`,
   `sqlite_autoindex_*` for UNIQUEs), so shipping it verbatim would fail
   validation with "Pre-packaged database has an invalid schema".
2. Offline day-1 data: PD + Serie C + 17FC schedules/standings with the
   3 Ostellato squads, copied from the live DB.

So this script creates the tables with the exact SQL Room itself generates
(extracted from `VolleyDatabase_Impl.java`, produced by KSP from the
entities — run `./gradlew :app:compileDebugKotlin` first), then copies all
rows from the live DB (`../volley/data/volley.db` by default).

Usage (from the volley-mobile repo root):
    python tools/build_seed.py [--live PATH] [--impl PATH]

Re-run after any `@Entity` change and after refreshing the live DB.
"""

from __future__ import annotations

import argparse
import json
import pathlib
import re
import sqlite3
import sys

REPO = pathlib.Path(__file__).resolve().parents[1]
DEFAULT_LIVE = REPO.parent / "volley" / "data" / "volley.db"
DEFAULT_IMPL = (
    REPO
    / "app"
    / "build"
    / "generated"
    / "ksp"
    / "debug"
    / "java"
    / "it"
    / "volley"
    / "ostellato"
    / "data"
    / "VolleyDatabase_Impl.java"
)
OUT_DB = REPO / "app" / "src" / "main" / "assets" / "seed.db"

TABLE_COLUMNS: dict[str, list[str]] = {
    "seasons": ["id", "name"],
    "campionati": ["id", "season_id", "name"],
    "teams": [
        "id",
        "societa_id",
        "campionato",
        "name_display",
        "name_societa",
        "logo_url",
        "is_ostellato",
    ],
    "matches": [
        "id",
        "source_match_id",
        "campionato_id",
        "giornata",
        "gara",
        "kickoff_at",
        "home_team_id",
        "away_team_id",
        "sets_home",
        "sets_away",
        "result",
        "sets_detail",
        "status",
        "venue",
    ],
    "standings": [
        "id",
        "campionato_id",
        "team_id",
        "giornata",
        "pos",
        "points",
        "pg",
        "pv",
        "pp",
        "sf",
        "ss",
        "qs",
        "pf",
        "ps",
        "qp",
        "penalty",
    ],
    "meta": ["key", "value"],
}

# Session 3 accept: fresh install shows these with 3 Ostellato rows, no network.
EXPECTED_CURRENT_STANDINGS = {93377: 14, 92491: 14, 93822: 8}
EXPECTED_OSTELLATO = [
    ("17fc", "VOLLEY OSTELLATO FE"),
    ("prima-divisione", "MAZZANTI VOLLEY OSTELLATO"),
    ("serie-c", "VOLLEY OSTELLATO FE"),
]


def room_create_statements(impl_path: pathlib.Path) -> list[str]:
    """Extract Room's own CREATE TABLE/INDEX SQL from the generated impl."""
    if not impl_path.exists():
        raise SystemExit(
            f"Generated Room impl not found: {impl_path}\n"
            "Run ./gradlew :app:compileDebugKotlin first."
        )
    text = impl_path.read_text(encoding="utf-8")
    raw = re.findall(r'db\.execSQL\("((?:[^"\\]|\\.)*)"\);', text)
    statements = []
    for stmt in raw:
        try:
            sql = json.loads(f'"{stmt}"')
        except json.JSONDecodeError:
            sql = stmt
        if sql.startswith("CREATE") and "room_master_table" not in sql:
            statements.append(sql)
    tables = [s for s in statements if s.startswith("CREATE TABLE")]
    if len(tables) != len(TABLE_COLUMNS):
        raise SystemExit(
            f"Expected {len(TABLE_COLUMNS)} CREATE TABLE statements, "
            f"found {len(tables)} in {impl_path}"
        )
    return statements


def build(live_path: pathlib.Path, impl_path: pathlib.Path) -> pathlib.Path:
    if not live_path.exists():
        raise SystemExit(f"Live DB not found: {live_path} (use --live PATH)")
    OUT_DB.parent.mkdir(parents=True, exist_ok=True)
    if OUT_DB.exists():
        OUT_DB.unlink()

    new = sqlite3.connect(str(OUT_DB))
    try:
        for sql in room_create_statements(impl_path):
            new.execute(sql)
        new.execute(f"ATTACH DATABASE '{live_path}' AS live")
        for table, cols in TABLE_COLUMNS.items():
            col_list = ", ".join(f'"{c}"' for c in cols)
            live_cols = [r[1] for r in new.execute(f'PRAGMA live.table_info("{table}")')]
            missing = [c for c in cols if c not in live_cols]
            if missing:
                raise SystemExit(f"Live DB table {table} lacks columns {missing}")
            new.execute(
                f'INSERT INTO main."{table}" ({col_list}) '
                f'SELECT {col_list} FROM live."{table}"'
            )
        # Keep AUTOINCREMENT counters in sync with the copied row ids.
        new.execute("DELETE FROM main.sqlite_sequence")
        new.execute(
            "INSERT INTO main.sqlite_sequence (name, seq) "
            "SELECT name, seq FROM live.sqlite_sequence"
        )
        new.commit()
        verify(new, live_path)
    finally:
        new.close()
    return OUT_DB


def verify(new: sqlite3.Connection, live_path: pathlib.Path) -> None:
    live = sqlite3.connect(str(live_path))
    try:
        for table in TABLE_COLUMNS:
            n_new = new.execute(f'SELECT COUNT(*) FROM main."{table}"').fetchone()[0]
            n_live = live.execute(f'SELECT COUNT(*) FROM "{table}"').fetchone()[0]
            if n_new != n_live:
                raise SystemExit(f"{table}: copied {n_new}, live has {n_live}")
            print(f"{table}: {n_new} rows")
        ostellato = new.execute(
            "SELECT campionato, name_display FROM teams "
            "WHERE societa_id = 4010 ORDER BY campionato"
        ).fetchall()
        if ostellato != EXPECTED_OSTELLATO:
            raise SystemExit(f"Ostellato rows mismatch: {ostellato}")
        print(f"ostellato squads: {len(ostellato)}")
        for cid, expected in EXPECTED_CURRENT_STANDINGS.items():
            n = new.execute(
                "SELECT COUNT(*) FROM standings "
                "WHERE campionato_id = ? AND giornata = 0",
                (cid,),
            ).fetchone()[0]
            if n != expected:
                raise SystemExit(f"campionato {cid}: {n} standings, expected {expected}")
            print(f"campionato {cid}: {n} teams in classifica")
        integrity = new.execute("PRAGMA integrity_check").fetchone()[0]
        if integrity != "ok":
            raise SystemExit(f"integrity_check: {integrity}")
    finally:
        live.close()


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Build assets/seed.db from live volley.db")
    parser.add_argument("--live", type=pathlib.Path, default=DEFAULT_LIVE)
    parser.add_argument("--impl", type=pathlib.Path, default=DEFAULT_IMPL)
    args = parser.parse_args(argv)
    out = build(args.live, args.impl)
    print(f"seed written: {out} ({out.stat().st_size} bytes)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
