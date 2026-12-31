import contextlib
import copy
import io
import json
import unittest
from pathlib import Path
from tempfile import TemporaryDirectory

from model_gate import canonical
from check_gate import aggregate, check_gate, dump, NAMES


class GateTest(unittest.TestCase):
    def setUp(self):
        self.reports = [dict(skill=n, blockers=0, major=0, minor=0, findings=[]) for n in NAMES]

    def test_negative_control(self):
        with TemporaryDirectory() as folder, contextlib.redirect_stdout(io.StringIO()):
            out = Path(folder)/"gate.json"
            for blocked in (False, True):
                if blocked:
                    self.reports[0].update(blockers=1, findings=[
                        dict(severity="Blocker", issue="injected missing path", evidence="fixture")])
                for report in self.reports:
                    dump(Path(folder)/(report["skill"]+".json"), report)
                self.assertEqual(check_gate(folder, out), int(blocked))
                self.assertEqual(json.loads(out.read_text("utf8"))["status"], "FAIL" if blocked else "PASS")

    def test_missing_or_duplicate(self):
        for items in (self.reports[1:], self.reports[:-1]+[self.reports[0]]):
            with self.assertRaises(ValueError):
                aggregate(items)

    def test_model_case(self):
        report={**self.reports[0], "blockers":1, "findings":[dict(severity="blocker",issue="probe",evidence="source")]}
        with self.assertRaises(ValueError):
            aggregate([report]+self.reports[1:])
        fixed=canonical(report)
        self.assertEqual(report["findings"][0]["severity"],"blocker")
        self.assertEqual(aggregate([fixed]+self.reports[1:])["status"],"FAIL")
        with self.assertRaises(ValueError):
            canonical({"findings":[{"severity":"ignore"}]})

    def test_counters(self):
        for bad in (-1, 1, True, "0"):
            items = copy.deepcopy(self.reports)
            items[0]["blockers"] = bad
            with self.assertRaises(ValueError):
                aggregate(items)


if __name__ == "__main__":
    unittest.main()
