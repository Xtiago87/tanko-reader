#!/usr/bin/env python3
"""Generates the synthetic test library in tools/fixtures/library (see README.md).

Only the Python standard library is used and the output is deterministic: the same script always
writes the same bytes, so `--check` can compare the committed files with a fresh generation.
"""

import argparse
import sys
import unicodedata
from dataclasses import dataclass
from pathlib import Path

LIBRARY = Path(__file__).resolve().parent / "library"


@dataclass(frozen=True)
class Book:
    """What a fixture shows, independent of the file format it is written in."""

    path: str  # relative to the library folder; the extension picks the writer
    title: str  # ASCII only: it goes straight into a PDF string
    pages: int
    width: int
    height: int
    background: tuple[float, float, float]


RED, BLUE, GREEN = (0.75, 0.15, 0.2), (0.15, 0.35, 0.75), (0.1, 0.55, 0.3)
PURPLE = (0.5, 0.3, 0.6)
MANGA = {"pages": 6, "width": 600, "height": 1200}
COMIC = {"pages": 6, "width": 800, "height": 1200}

# Series names are made up on purpose: never use the title of an existing work.
BOOKS = [
    Book("Mangá/Lâmina do Vento/Cap 01.pdf", "Lamina do Vento Cap 01", background=RED, **MANGA),
    Book("Mangá/Lâmina do Vento/Cap 02.pdf", "Lamina do Vento Cap 02", background=BLUE, **MANGA),
    Book("Mangá/Lâmina do Vento/Cap 03.pdf", "Lamina do Vento Cap 03", background=GREEN, **MANGA),
    Book("HQ/Capitã Aurora/Arco 1/Vol 1.pdf", "Arco 1 Vol 1", background=RED, **COMIC),
    Book("HQ/Capitã Aurora/Arco 1/Vol 2.pdf", "Arco 1 Vol 2", background=BLUE, **COMIC),
    Book("HQ/Capitã Aurora/Arco 1/Vol 3.pdf", "Arco 1 Vol 3", background=GREEN, **COMIC),
    # A loose PDF next to a subfolder: becomes the "Avulsos" series.
    Book("HQ/Capitã Aurora/Especial.pdf", "Especial (avulso)", background=PURPLE, **{**COMIC, "pages": 4}),
]


def pdf_page_content(book: Book, number: int) -> bytes:
    """Big page number, title at the top, position at the bottom and yellow marks at mid-height."""
    w, h = book.width, book.height
    digit, title, footer = round(w * 0.55), round(w * 0.06), round(w * 0.05)
    red, green, blue = book.background
    return (
        f"{red} {green} {blue} rg 0 0 {w} {h} re f\n"
        f"0 0 0 RG 6 w 20 20 {w - 40} {h - 40} re S\n"
        f"1 1 1 rg BT /F1 {digit} Tf {w / 2 - digit * 0.28:.0f} {h / 2 - digit * 0.35:.0f} Td ({number}) Tj ET\n"
        f"1 1 1 rg BT /F1 {title} Tf 40 {h - 40 - title} Td ({book.title}) Tj ET\n"
        f"1 1 1 rg BT /F1 {footer} Tf 40 50 Td (pag {number}/{book.pages} - TOPO acima / FIM aqui) Tj ET\n"
        f"1 0.9 0 rg 0 {h / 2 - 4} 30 8 re f {w - 30} {h / 2 - 4} 30 8 re f\n"
    ).encode("ascii")


def write_pdf(book: Book) -> bytes:
    # Object numbers: 1 = font, then one content stream per page, then the pages, the tree and the catalog.
    first_page = 2 + book.pages
    tree = first_page + book.pages
    objects = [b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold >>"]
    for number in range(1, book.pages + 1):
        content = pdf_page_content(book, number)
        objects.append(b"<< /Length %d >>\nstream\n%s\nendstream" % (len(content), content))
    for index in range(book.pages):
        objects.append(
            f"<< /Type /Page /Parent {tree} 0 R /MediaBox [0 0 {book.width} {book.height}] "
            f"/Contents {2 + index} 0 R /Resources << /Font << /F1 1 0 R >> >> >>".encode("ascii")
        )
    kids = " ".join(f"{first_page + index} 0 R" for index in range(book.pages))
    objects.append(f"<< /Type /Pages /Kids [{kids}] /Count {book.pages} >>".encode("ascii"))
    objects.append(f"<< /Type /Catalog /Pages {tree} 0 R >>".encode("ascii"))

    out = bytearray(b"%PDF-1.4\n")
    offsets = []
    for number, body in enumerate(objects, start=1):
        offsets.append(len(out))
        out += b"%d 0 obj\n%s\nendobj\n" % (number, body)
    xref = len(out)
    size = len(objects) + 1
    out += b"xref\n0 %d\n0000000000 65535 f \n" % size
    for offset in offsets:
        out += b"%010d 00000 n \n" % offset
    out += b"trailer\n<< /Size %d /Root %d 0 R >>\nstartxref\n%d\n%%%%EOF\n" % (size, len(objects), xref)
    return bytes(out)


# One writer per extension: Book -> file bytes. New formats (#72) register here.
WRITERS = {".pdf": write_pdf}


def render(book: Book) -> bytes:
    return WRITERS[Path(book.path).suffix](book)


def generate(library: Path) -> None:
    for book in BOOKS:
        target = library / book.path
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(render(book))
        print(f"gerado: {book.path}")


def check(library: Path) -> list[str]:
    """Problems found: missing, different or unknown files (nothing but generated files may live here)."""
    problems = []
    expected = {book.path: render(book) for book in BOOKS}
    # macOS may hand back decomposed accents ("a" + U+0301), so names are compared in NFC.
    found = {
        unicodedata.normalize("NFC", path.relative_to(library).as_posix()): path
        for path in library.rglob("*")
        if path.is_file() and path.name != ".DS_Store"
    }
    for name, content in expected.items():
        if name not in found:
            problems.append(f"faltando: {name}")
        elif found[name].read_bytes() != content:
            problems.append(f"diferente do gerador: {name}")
    problems += [f"não vem do gerador: {name}" for name in sorted(found.keys() - expected.keys())]
    return problems


def main() -> int:
    parser = argparse.ArgumentParser(description="Gera a biblioteca sintética de testes.")
    parser.add_argument("--check", action="store_true", help="só confere os arquivos, sem gravar nada")
    parser.add_argument("--out", type=Path, default=LIBRARY, help="pasta de destino (padrão: tools/fixtures/library)")
    args = parser.parse_args()
    if not args.check:
        generate(args.out)
        return 0
    problems = check(args.out)
    for problem in problems:
        print(problem, file=sys.stderr)
    if problems:
        print("Rode: python3 tools/fixtures/generate.py", file=sys.stderr)
        return 1
    print(f"{len(BOOKS)} fixtures conferidas.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
