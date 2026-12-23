import os
import signal
import subprocess
import sys
import unittest
from pathlib import Path

from pc_processes import Processes


@unittest.skipUnless(sys.platform == "linux" and hasattr(os, "pidfd_open"), "Linux pidfds")
class ProcessActions(unittest.TestCase):
    def test_only_matching_process_can_be_stopped(self):
        for force in (False, True):
            with subprocess.Popen(["sleep", "60"]) as child:
                try:
                    sample = Processes()
                    row = (Path("/proc") / str(child.pid) / "stat").read_text()
                    start = int(row.rsplit(")", 1)[1].split()[19])
                    target = f"{child.pid}:{start}"
                    self.assertEqual(sample.end("sleep", [f"{child.pid}:{start+1}"], force=force)["sent"], 0)
                    self.assertEqual(sample.end("wrong", [target], force=force)["sent"], 0)
                    self.assertIsNone(child.poll())
                    self.assertEqual(sample.end("sleep", [target], force=force)["sent"], 1)
                    self.assertEqual(child.wait(timeout=3), -(signal.SIGKILL if force else signal.SIGTERM))
                finally:
                    if child.poll() is None:
                        child.kill()
