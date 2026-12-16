#!/usr/bin/env python3
"""Listen on /dev/socket/logdw and write each Android log message as "<priority> <tag>: <text>".

usage: fake_logd.py <log-file>
Stands in for logd, so that a program that logs through liblog, such as dex2oat run under
qemu-arm by dex2oat_host.sh, leaves its messages in a file. Runs until it is killed.
"""
import os
import socket
import sys

PRIO = "??VDIWEFS"


def main():
    path = "/dev/socket/logdw"
    os.makedirs(os.path.dirname(path), exist_ok=True)
    if os.path.exists(path):
        os.unlink(path)
    s = socket.socket(socket.AF_UNIX, socket.SOCK_DGRAM)
    s.bind(path)
    os.chmod(path, 0o777)
    with open(sys.argv[1], "w", encoding="utf-8", errors="replace") as out:
        while True:
            d = s.recv(65536)
            # log id (1), tid (2), seconds (4), nanoseconds (4), priority (1), tag, text
            if len(d) < 13:
                continue
            tag, _, rest = d[12:].partition(b"\0")
            text = rest.split(b"\0")[0]
            p = PRIO[d[11]] if d[11] < len(PRIO) else "?"
            out.write("%s %s: %s\n" % (p, tag.decode("utf-8", "replace"), text.decode("utf-8", "replace")))
            out.flush()


if __name__ == "__main__":
    main()
