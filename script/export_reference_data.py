#!/usr/bin/env python3
"""Export the PostgreSQL tables listed in doc/data-dictionary/reference-data.md.

Install Python on macOS with Homebrew:
  brew install python

From the repository root, create and activate a virtual environment, then
install the exporter dependencies:

  python3 -m venv .venv
  source .venv/bin/activate
  python3 -m pip install 'psycopg[binary]' XlsxWriter

Keep the virtual environment active in the terminal where you run the exporter.

To use a remote database, start the tunnel in one terminal:

  script/remote_db_tunnel -d dev

Leave it running, then use the displayed database name, user and password in
another terminal:

  script/export_reference_data --database DATABASE --user USER

The script will prompt for the password interactively without echoing it.

By default the workbook is written to /tmp/<yyyyMMddHHmmss>_cas_reference_data.xlsx;
use --output to choose a different path.

The tunnel defaults to localhost:5432;
use --host and --port if necessary, including when the tunnel uses -p.
"""

import argparse
import getpass
import re
import sys
from datetime import datetime
from pathlib import Path
from tempfile import TemporaryDirectory


CATALOGUE = Path(__file__).resolve().parents[1] / "doc/data-dictionary/reference-data.md"
TABLE_ROW = re.compile(r"^\|\s*\[db table:\s*([a-z_][a-z0-9_]*)\]\([^)]+\)\s*\|", re.MULTILINE)


class ExportError(Exception):
    pass


def worksheet_names(tables):
    names = {table: table for table in tables if len(table) <= 31}
    for table in tables:
        if table in names:
            continue
        index = 1
        while True:
            suffix = f"_{index}"
            name = table[:31 - len(suffix)] + suffix
            if name not in names.values():
                names[table] = name
                break
            index += 1
    return names


def write_row(worksheet, table, row_index, values):
    for column_index, value in enumerate(values):
        if value is None:
            continue
        if isinstance(value, bool):
            status = worksheet.write_boolean(row_index, column_index, value)
        elif isinstance(value, int) and abs(value) < 10**15:
            status = worksheet.write_number(row_index, column_index, value)
        else:
            status = worksheet.write_string(row_index, column_index, str(value))
        if status != 0:
            raise ValueError(
                f"{table}: row {row_index + 1}, column {column_index + 1} exceeds an Excel limit"
            )


def catalogue_tables():
    tables = list(dict.fromkeys(TABLE_ROW.findall(CATALOGUE.read_text(encoding="utf-8"))))
    if not tables:
        raise ValueError(f"No database table entries found in {CATALOGUE}")
    return tables


def export(output, schema, tables, connection_options):
    try:
        import psycopg
        from psycopg import sql
        from xlsxwriter import Workbook
        from xlsxwriter.exceptions import XlsxWriterException
    except ImportError as error:
        raise ExportError(f"{error}. See --help for dependency installation.") from error

    names = worksheet_names(tables)

    try:
        with TemporaryDirectory(dir=output.parent) as temp_dir:
            temporary_output = Path(temp_dir) / output.name
            with psycopg.connect(**connection_options) as connection:
                connection.execute("SET TRANSACTION ISOLATION LEVEL REPEATABLE READ, READ ONLY")
                with Workbook(str(temporary_output), {"constant_memory": True, "tmpdir": temp_dir}) as workbook:
                    for table in tables:
                        worksheet = workbook.add_worksheet(names[table])
                        worksheet.freeze_panes(1, 0)
                        if names[table] != table:
                            worksheet.set_header(f"&L{table}")
                        with connection.cursor() as cursor:
                            cursor.execute(sql.SQL("SELECT * FROM {}").format(sql.Identifier(schema, table)))
                            write_row(worksheet, table, 0, (column.name for column in cursor.description))
                            for row_index, values in enumerate(cursor, start=1):
                                write_row(worksheet, table, row_index, values)
            temporary_output.replace(output)
    except (psycopg.Error, XlsxWriterException) as error:
        raise ExportError(str(error)) from error
    return len(tables)


def main():
    parser = argparse.ArgumentParser(
        description=__doc__,
        formatter_class=argparse.RawDescriptionHelpFormatter,
    )
    parser.add_argument(
        "--output",
        type=Path,
        default=Path(f"/tmp/{datetime.now():%Y%m%d%H%M%S}_cas_reference_data.xlsx"),
        help="Path to the output .xlsx file (default: /tmp/<yyyyMMddHHmmss>_cas_reference_data.xlsx)",
    )
    parser.add_argument("--schema", default="public", help="PostgreSQL schema (default: public)")
    parser.add_argument("--database", required=True, help="Database name")
    parser.add_argument("--user", required=True, help="Database user")
    parser.add_argument("--host", default="localhost", help="Database host (default: localhost)")
    parser.add_argument("--port", type=int, default=5432, help="Database port (default: 5432)")
    args = parser.parse_args(sys.argv[1:] or ["--help"])
    if args.output.suffix.lower() != ".xlsx":
        parser.error("--output must have an .xlsx extension")
    if not 1 <= args.port <= 65535:
        parser.error("port must be between 1 and 65535")
    try:
        tables = catalogue_tables()
        print(f"The following {len(tables)} tables will be exported from schema '{args.schema}':")
        for table in tables:
            print(f"  - {table}")
        if input("Is this list correct? [y/N] ").strip().lower() not in ("y", "yes"):
            parser.exit(1, "Export cancelled\n")
        connection_options = {
            "dbname": args.database,
            "user": args.user,
            "host": args.host,
            "port": args.port,
            "password": getpass.getpass("Database password: "),
        }
        count = export(args.output, args.schema, tables, connection_options)
    except (EOFError, KeyboardInterrupt):
        parser.exit(1, "\nExport cancelled\n")
    except (OSError, ValueError, ExportError) as error:
        parser.exit(1, f"Export failed: {error}\n")
    print(f"Exported {count} tables to {args.output}")


if __name__ == "__main__":
    main()
