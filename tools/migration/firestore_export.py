"""Convert Firestore REST document JSON to neutral JSONL for a Supabase import."""
import argparse
import json
import sys

COLLECTIONS = {
    "lesson_notes", "assessments", "custom_exercises", "pedagogical_logs",
    "student_grades", "timetable_slots", "attendance_records",
}


def decode(value):
    if "nullValue" in value:
        return None
    for key in ("stringValue", "booleanValue", "timestampValue", "referenceValue",
                "bytesValue", "doubleValue"):
        if key in value:
            return value[key]
    if "integerValue" in value:
        return int(value["integerValue"])
    if "arrayValue" in value:
        return [decode(item) for item in value["arrayValue"].get("values", [])]
    if "mapValue" in value:
        return {key: decode(item) for key, item in value["mapValue"].get("fields", {}).items()}
    if "geoPointValue" in value:
        return value["geoPointValue"]
    raise ValueError("Unsupported Firestore value: " + repr(value))


def convert(document, user_ids=None):
    name = document["name"]
    if "/documents/" not in name:
        raise ValueError("Invalid document name: " + name)
    parts = name.split("/documents/", 1)[1].split("/")
    if len(parts) != 4 or parts[0] != "users" or parts[2] not in COLLECTIONS:
        return None
    legacy_id = parts[1]
    if user_ids is not None and legacy_id not in user_ids:
        raise ValueError("Missing user mapping for " + legacy_id)
    return {
        "legacy_user_id": legacy_id,
        "user_id": user_ids[legacy_id] if user_ids is not None else None,
        "collection": parts[2],
        "document_id": parts[3],
        "data": {key: decode(value) for key, value in document.get("fields", {}).items()},
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("input", help="JSON array or REST response containing documents")
    parser.add_argument("--user-map", help="JSON object mapping legacy IDs to destination IDs")
    args = parser.parse_args()
    with open(args.input, encoding="utf-8") as source:
        raw = json.load(source)
    ids = None
    if args.user_map:
        with open(args.user_map, encoding="utf-8") as source:
            ids = json.load(source)
    documents = raw if isinstance(raw, list) else raw["documents"]
    rows = [row for doc in documents if (row := convert(doc, ids)) is not None]
    for row in rows:
        print(json.dumps(row, ensure_ascii=False, allow_nan=False))


if __name__ == "__main__":
    try:
        main()
    except (ValueError, KeyError, TypeError, OSError) as error:
        print(str(error), file=sys.stderr)
        sys.exit(1)
