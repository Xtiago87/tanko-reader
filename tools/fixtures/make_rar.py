#!/usr/bin/env python3
"""Makes the RAR fixtures (CBR, #72) with the official trial of RAR from rarlab.com (see README.md).

There is no free program that writes RAR, so generate.py cannot make these files: they are committed,
and `generate.py --check` compares them with rar.sha256, which this script rewrites. RAR is only run,
from a folder outside the repository; it is never committed. RAR 7 no longer writes the RAR4 format,
so 6.24 is needed for it.

    python3 tools/fixtures/make_rar.py --rar7 /tmp/rar730/rar/rar --rar6 /tmp/rar624/rar/rar
"""

from __future__ import annotations

import argparse
import hashlib
import os
import subprocess
import tempfile
from pathlib import Path

from generate import BLUE, GREEN, LIBRARY, MALICIOUS, MANGA, PURPLE, RAR_SUMS, RED, Book, comic_entries, comic_page

SERIES = "Quadrinhos/Farol de Sal"
# -cfg- ignores the settings of the machine, -ds keeps the order given, -tsm1 keeps whole seconds.
COMMON = ["-cfg-", "-idq", "-ds", "-m5", "-tsm1", "-tsc-", "-tsa-"]
RAR4, SOLID, SEPARATE = ["-ma4"], ["-s"], ["-s-"]


class Maker:
    def __init__(self, rar7: Path, rar6: Path) -> None:
        self.rar7, self.rar6 = rar7.resolve(), rar6.resolve()

    def make(self, files: list[tuple[str, bytes | Path | int]], *switches: str, volume: int = 1) -> bytes:
        """The archive of [files] in this order. A Path is a link to it, a number that many zeros."""
        rar = self.rar6 if "-ma4" in switches else self.rar7
        with tempfile.TemporaryDirectory() as folder:
            content = Path(folder, "content")
            for name, data in files:
                target = content / name
                target.parent.mkdir(parents=True, exist_ok=True)
                if isinstance(data, Path):
                    target.symlink_to(data)
                    continue
                with target.open("wb") as out:
                    out.truncate(data) if isinstance(data, int) else out.write(data)
                os.utime(target, (315_532_800, 315_532_800))  # 1980-01-01
            command = [str(rar), "a", *COMMON, *switches, "../out.rar", *(name for name, _ in files)]
            print(" ".join(["rar", *command[1:]]))
            subprocess.run(command, cwd=content, check=True, stdin=subprocess.DEVNULL)
            made = sorted(Path(folder).glob("out*.rar"))
            return made[volume - 1].read_bytes()


def library(maker: Maker) -> dict[str, bytes]:
    def book(number: int, color: tuple[float, float, float], pages: int = 6) -> list[tuple[str, bytes]]:
        title = f"Farol de Sal Cap {number:02}"
        return comic_entries(Book("", title, background=color, **{**MANGA, "pages": pages}))

    return {
        f"{SERIES}/Cap 01.cbr": maker.make(book(1, RED, pages=11), *SOLID),
        f"{SERIES}/Cap 02.CBR": maker.make(book(2, BLUE), *SEPARATE),
        f"{SERIES}/Cap 03.cbr": maker.make(book(3, GREEN), *RAR4, *SOLID),
        f"{SERIES}/Cap 04.cbr": maker.make(book(4, PURPLE), *RAR4, *SEPARATE),
    }


def hostile(maker: Maker) -> dict[str, bytes]:
    pages = [(f"{number}.png", comic_page(Book("", f"Teste {number}", 3, 200, 300, GREEN), number)) for number in range(1, 4)]
    solid = maker.make(pages, *SOLID)
    separate = maker.make(pages, *SEPARATE)

    def damaged(archive: bytes, at: int) -> bytes:
        """One byte changed, in the data of the second page."""
        return archive[:at] + bytes([archive[at] ^ 0xFF]) + archive[at + 1 :]

    text = b"".join(b"linha %d do texto, que nao e uma imagem\n" % line for line in range(3000))
    links = [("1.png", pages[0][1]), ("2.png", Path("/etc/hosts")), ("pasta.png/3.png", pages[2][1])]
    return {
        "senha.cbr": maker.make(pages, "-psenha"),
        "senha-nomes.cbr": maker.make(pages, "-hpsenha"),
        "senha-rar4.cbr": maker.make(pages, *RAR4, "-psenha"),
        "senha-nomes-rar4.cbr": maker.make(pages, *RAR4, "-hpsenha"),
        "corrompido.cbr": damaged(separate, len(separate) // 2),
        "corrompido-solido.cbr": damaged(solid, len(solid) * 3 // 4),
        "truncado.cbr": solid[: len(solid) * 2 // 3],
        "truncado-rar4.cbr": (rar4 := maker.make(pages, *RAR4, *SOLID))[: len(rar4) * 2 // 3],
        "parte1.cbr": maker.make(pages, "-v1k", "-m0"),
        "parte2.cbr": maker.make(pages, "-v1k", "-m0", volume=2),
        "parte1-rar4.cbr": maker.make(pages, *RAR4, "-v1k", "-m0"),
        "links.cbr": maker.make(links, "-ol", *SEPARATE),
        "links-rar4.cbr": maker.make(links, *RAR4, "-ol", *SEPARATE),
        "caminho.cbr": maker.make(pages, "-ap../../fora"),
        "caminho-rar4.cbr": maker.make(pages, *RAR4, "-ap../../fora"),
        # 65 MB in one page, over the limit of 64.
        "bomba-bytes.cbr": maker.make([pages[0], ("2.png", 65 << 20), pages[2]], *SOLID),
        "bomba-bytes-separada.cbr": maker.make([pages[0], ("2.png", 65 << 20), pages[2]], *SEPARATE),
        # A dictionary of 1 GB. RAR only writes it when there is as much to pack.
        "dicionario.cbr": maker.make([pages[0], ("lixo.bin", 1100 << 20)], *SOLID, "-md1g"),
        # 1.1 GB of zeros between the pages: takes seconds to unpack, for the tests of closing in the middle.
        "demorado.cbr": maker.make([pages[0], ("lixo.bin", 1100 << 20), pages[1]], *SOLID),
        # The text model of RAR4 (PPMd): 1 MB and 128 MB of memory.
        "texto-rar4.cbr": maker.make([("leia.txt", text), *pages], *RAR4, *SOLID, "-mc16:1t+"),
        "texto-128mb-rar4.cbr": maker.make([("leia.txt", text), *pages], *RAR4, *SOLID, "-mc16:128t+"),
    }


def main() -> None:
    parser = argparse.ArgumentParser(description="Gera as fixtures em RAR com o RAR oficial.")
    parser.add_argument("--rar7", type=Path, required=True, help="programa rar 7.x, para RAR5")
    parser.add_argument("--rar6", type=Path, required=True, help="programa rar 6.24, para RAR4")
    args = parser.parse_args()
    maker = Maker(args.rar7, args.rar6)
    sums = []
    for folder, files in ((LIBRARY, library(maker)), (MALICIOUS, hostile(maker))):
        for name, content in files.items():
            target = folder / name
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(content)
            sums.append(f"{hashlib.sha256(content).hexdigest()}  {folder.name}/{name}\n")
            print(f"gerado: {folder.name}/{name} ({len(content)} bytes)")
    RAR_SUMS.write_text("".join(sums), encoding="utf-8")


if __name__ == "__main__":
    main()
