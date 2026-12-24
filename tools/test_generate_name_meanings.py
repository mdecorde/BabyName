import unittest

from generate_name_meanings import build_variant_mappings


def edge(left, right, relation="variant", target_type="fn"):
    return {
        "name": left,
        "name_id": f"{left}-fn",
        "type": "forename",
        "related_name": right,
        "related_id": f"{right}-{target_type}",
        "relation": relation,
    }


class VariantMappingsTest(unittest.TestCase):
    def test_only_unique_direct_canonical_variants_are_included(self):
        records = [
            {"name": "harry", "aliases": []},
            {"name": "harjass", "aliases": ["harry", "h"]},
            {"name": "hannah", "aliases": ["anna"]},
        ]
        edges = [
            edge("henri", "harry"),
            edge("heinz", "h"),
            edge("annette", "harry"),
            edge("annette", "hannah"),
            edge("surnamematch", "harry", target_type="sn"),
            edge("similarname", "harry", relation="similar"),
            edge("anna", "hannah"),
        ]

        self.assertEqual(
            [{"name": "henri", "variantOf": "harry"}],
            build_variant_mappings(records, edges),
        )


if __name__ == "__main__":
    unittest.main()
