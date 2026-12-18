import unittest
from firestore_export import convert, decode


class ExportTests(unittest.TestCase):
    def test_nested_values(self):
        value = {"mapValue": {"fields": {"scores": {"arrayValue": {
            "values": [{"integerValue": "12"}, {"nullValue": None}]
        }}}}}
        self.assertEqual(decode(value), {"scores": [12, None]})

    def test_record_and_mapping(self):
        doc = {"name": "projects/p/databases/(default)/documents/users/old/lesson_notes/n",
               "fields": {"title": {"stringValue": "درس"}}}
        row = convert(doc, {"old": "new"})
        self.assertEqual(row["user_id"], "new")
        self.assertEqual(row["data"], {"title": "درس"})
        with self.assertRaises(ValueError):
            convert(doc, {})

    def test_unrelated_document(self):
        self.assertIsNone(convert({"name": "p/documents/users/old"}))


if __name__ == "__main__":
    unittest.main()
