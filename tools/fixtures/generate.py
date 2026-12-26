#!/usr/bin/env python3
"""Generates the synthetic test library in tools/fixtures/library and the hostile files in
tools/fixtures/malicious (see README.md). The RAR files come from make_rar.py: here they are only
compared with the hashes in rar.sha256.

Only the Python standard library is used and the output is deterministic: the same script always
writes the same bytes, so `--check` can compare the committed files with a fresh generation.
"""

from __future__ import annotations

import argparse
import hashlib
import io
import struct
import sys
import tarfile
import unicodedata
import zlib
from dataclasses import dataclass
from pathlib import Path

LIBRARY = Path(__file__).resolve().parent / "library"
MALICIOUS = Path(__file__).resolve().parent / "malicious"
RAR_SUMS = Path(__file__).resolve().parent / "rar.sha256"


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
STRIP = {"pages": 3, "width": 800, "height": 8000}
# One wide page: shorter than the screen in vertical mode, also on a tablet on its side (16:10).
SHORT = {"pages": 1, "width": 800, "height": 400}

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
    # Comic archives (#72) in one series with a PDF, and an extension in capitals. The 11 pages of the
    # first one need natural order.
    Book("Quadrinhos/Maré de Papel/Cap 01.cbz", "Mare de Papel Cap 01", background=RED, **{**MANGA, "pages": 11}),
    Book("Quadrinhos/Maré de Papel/Cap 02.cb7", "Mare de Papel Cap 02", background=BLUE, **MANGA),
    Book("Quadrinhos/Maré de Papel/Cap 03.CBT", "Mare de Papel Cap 03", background=GREEN, **MANGA),
    Book("Quadrinhos/Maré de Papel/Cap 04.pdf", "Mare de Papel Cap 04", background=PURPLE, **MANGA),
    # The CBR files of this series come from make_rar.py; this one follows them.
    Book("Quadrinhos/Farol de Sal/Cap 05.cbz", "Farol de Sal Cap 05", background=RED, **MANGA),
    # Long webtoon strips, for the vertical mode.
    Book("Quadrinhos/Torre de Neblina/Ep 01.cbz", "Torre de Neblina Ep 01", background=BLUE, **STRIP),
    Book("Quadrinhos/Torre de Neblina/Ep 02.cbz", "Torre de Neblina Ep 02", background=PURPLE, **STRIP),
    # A chapter shorter than the screen (#91): the "Próximo" card is on screen from the start.
    Book("Quadrinhos/Brisa Curta/Cap 01.pdf", "Brisa Curta Cap 01", background=GREEN, **SHORT),
    Book("Quadrinhos/Brisa Curta/Cap 02.pdf", "Brisa Curta Cap 02", background=BLUE, **SHORT),
]


def pdf_page_content(book: Book, number: int) -> bytes:
    """Big page number, title at the top, position at the bottom and yellow marks at mid-height."""
    w, h = book.width, book.height
    # The number leaves room for the title and the footer on a wide page.
    digit, title, footer = min(round(w * 0.55), round(h * 0.45)), round(w * 0.06), round(w * 0.05)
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


# --- Images -------------------------------------------------------------------------------------
# The deflate data is written by hand: the output of zlib changes between its versions, and the
# same bytes are needed on every machine.


class Bits:
    """Bit stream of deflate: values from the lowest bit, Huffman codes from the highest."""

    def __init__(self) -> None:
        self.out, self.pending, self.count = bytearray(), 0, 0

    def value(self, value: int, bits: int) -> None:
        self.pending |= value << self.count
        self.count += bits
        while self.count >= 8:
            self.out.append(self.pending & 0xFF)
            self.pending >>= 8
            self.count -= 8

    def code(self, code: int, bits: int) -> None:
        self.value(int(f"{code:0{bits}b}"[::-1], 2), bits)

    def finish(self) -> bytes:
        if self.count:
            self.value(0, 8 - self.count)
        return bytes(self.out)


def deflate(data: bytes, row: int) -> bytes:
    """Fixed-Huffman deflate that only looks for repeats of the previous byte and of the row above."""
    bits = Bits()
    bits.value(1, 1)
    bits.value(1, 2)

    def symbol(value: int) -> None:
        if value < 144:
            bits.code(0x30 + value, 8)
        elif value < 256:
            bits.code(0x190 + value - 144, 9)
        elif value < 280:
            bits.code(value - 256, 7)
        else:
            bits.code(0xC0 + value - 280, 8)

    def match(distance: int, at: int) -> int:
        if distance > at:
            return 0
        limit = min(258, len(data) - at)
        if data[at : at + limit] == (data[at - distance : at] * (limit // distance + 1))[:limit]:
            return limit
        size = 0
        while size < limit and data[at + size] == data[at + size - distance]:
            size += 1
        return size

    at = 0
    while at < len(data):
        size, distance = max((match(row, at), row), (match(1, at), 1))
        if size < 3:
            symbol(data[at])
            at += 1
            continue
        # Length: codes 257-284 come in groups of four per extra bit; 285 is 258.
        if size == 258:
            symbol(285)
        elif size < 11:
            symbol(254 + size)
        else:
            extra = (size - 3).bit_length() - 3
            symbol(257 + 4 * extra + ((size - 3) >> extra))
            bits.value((size - 3) & ((1 << extra) - 1), extra)
        # Distance: two codes per extra bit.
        if distance < 5:
            bits.code(distance - 1, 5)
        else:
            extra = (distance - 1).bit_length() - 2
            bits.code(2 * extra + ((distance - 1) >> extra), 5)
            bits.value((distance - 1) & ((1 << extra) - 1), extra)
        at += size
    symbol(256)
    return bits.finish()


def png(width: int, height: int, depth: int, palette: list[tuple[int, int, int]], compressed: bytes, adler: int) -> bytes:
    def chunk(kind: bytes, body: bytes) -> bytes:
        return struct.pack(">I", len(body)) + kind + body + struct.pack(">I", zlib.crc32(kind + body))

    return (
        b"\x89PNG\r\n\x1a\n"
        + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, depth, 3, 0, 0, 0))
        + chunk(b"PLTE", b"".join(bytes(color) for color in palette))
        + chunk(b"IDAT", b"\x78\x01" + compressed + struct.pack(">I", adler))
        + chunk(b"IEND", b"")
    )


# 5x7 letters, one number per row, the highest bit on the left.
FONT = {
    "A": "0E11111F111111", "B": "1E11111E11111E", "C": "0E11101010110E", "D": "1E11111111111E", "E": "1F10101E10101F",
    "F": "1F10101E101010", "G": "0E11101711110F", "I": "0E04040404040E", "L": "1010101010101F", "M": "111B1515111111",
    "N": "11191513111111", "O": "0E11111111110E", "P": "1E11111E101010", "Q": "0E11111115120D", "R": "1E11111E141211",
    "S": "0F10100E01011E", "T": "1F040404040404", "U": "1111111111110E", "V": "11111111110A04", "X": "11110A040A1111",
    "0": "0E11131519110E", "1": "040C040404040E", "2": "0E11010204081F", "3": "1F02040201110E", "4": "02060A121F0202",
    "5": "1F101E0101110E", "6": "0608101E11110E", "7": "1F010204080808", "8": "0E11110E11110E", "9": "0E11110F01020C",
    "/": "01010204081010", "-": "0000001F000000", " ": "00000000000000",
}
BACKGROUND, WHITE, BLACK, YELLOW = range(4)


def comic_page(book: Book, number: int) -> bytes:
    """The page of pdf_page_content drawn as a PNG of four colors, with a ruler on tall strips."""
    w, h = book.width, book.height
    rows = [bytearray([BACKGROUND]) * w for _ in range(h)]

    def rect(x: int, y: int, width: int, height: int, color: int) -> None:
        for line in rows[max(y, 0) : y + height]:
            line[x : x + width] = bytes([color]) * width

    def text(value: str, x: int, y: int, scale: int) -> None:
        for index, letter in enumerate(value.upper()):
            for line, pattern in enumerate(bytes.fromhex(FONT[letter])):
                for column in range(5):
                    if pattern >> (4 - column) & 1:
                        rect(x + (index * 6 + column) * scale, y + line * scale, scale, scale, WHITE)

    for x, y, width, height in ((20, 20, w - 40, 6), (20, h - 26, w - 40, 6), (20, 20, 6, h - 40), (w - 26, 20, 6, h - 40)):
        rect(x, y, width, height, BLACK)
    label = str(number)
    scale = w // 10 // len(label)
    text(label, (w - (6 * len(label) - 1) * scale) // 2, h // 2 - 7 * scale // 2, scale)
    text(book.title, 40, 44, w // 200)
    text(f"pag {number}/{book.pages} - TOPO acima / FIM aqui", 40, h - 80, w // 300)
    if h > 4 * w:
        for y in range(1000, h - 500, 1000):
            text(f"altura {y} de {h}", 40, y, w // 200)
    rect(0, h // 2 - 4, 30, 8, YELLOW)
    rect(w - 30, h // 2 - 4, 30, 8, YELLOW)

    packed: dict[bytes, bytes] = {}
    raw = bytearray()
    for line in map(bytes, rows):
        if line not in packed:
            packed[line] = bytes(line[i] << 6 | line[i + 1] << 4 | line[i + 2] << 2 | line[i + 3] for i in range(0, w, 4))
        raw += b"\0" + packed[line]
    palette = [tuple(round(c * 255) for c in book.background), (255, 255, 255), (0, 0, 0), (255, 230, 0)]
    return png(w, h, 2, palette, deflate(bytes(raw), row=1 + w // 4), zlib.adler32(raw))


# --- Archives -----------------------------------------------------------------------------------


def comic_entries(book: Book) -> list[tuple[str, bytes]]:
    """Pages out of natural order ("10.png" before "2.png"), with the files that other programs leave behind."""
    pages = {f"{number}.png": comic_page(book, number) for number in range(1, book.pages + 1)}
    return [
        ("ComicInfo.xml", b"<?xml version=\"1.0\"?><ComicInfo><Series>Teste</Series></ComicInfo>\n"),
        *sorted(pages.items()),
        ("Thumbs.db", b"nao e uma imagem"),
        ("__MACOSX/._1.png", b"nao e uma imagem"),
    ]


SYMLINK = 0o120777
REGULAR = 0o100644


@dataclass(frozen=True)
class ZipItem:
    name: str
    data: bytes  # as stored in the file
    mode: int = REGULAR
    unpacked: tuple[int, int] | None = None  # size and CRC when data is already deflated


def zip_bytes(items: list[ZipItem]) -> bytes:
    """Every entry has the first date a ZIP can hold: 1980-01-01."""
    out, central = bytearray(), bytearray()
    for item in items:
        size, crc = item.unpacked or (len(item.data), zlib.crc32(item.data))
        name = item.name.encode("utf-8")
        shared = struct.pack("<HHHHHIIIHH", 20, 0x800, 8 if item.unpacked else 0, 0, 0x21, crc, len(item.data), size, len(name), 0)
        central += b"PK\1\2" + struct.pack("<H", 0x0314) + shared + struct.pack("<HHHII", 0, 0, 0, item.mode << 16, len(out)) + name
        out += b"PK\3\4" + shared + name + item.data
    end = struct.pack("<HHHHIIH", 0, 0, len(items), len(items), len(central), len(out), 0)
    return bytes(out + central) + b"PK\5\6" + end


def write_cbz(book: Book) -> bytes:
    return zip_bytes([ZipItem(name, data) for name, data in comic_entries(book)])


def write_cbt(book: Book) -> bytes:
    out = io.BytesIO()
    with tarfile.open(fileobj=out, mode="w", format=tarfile.USTAR_FORMAT) as tar:
        for name, data in comic_entries(book):
            # TarInfo defaults: date 0, mode 644 and no owner.
            info = tarfile.TarInfo(name)
            info.size = len(data)
            tar.addfile(info, io.BytesIO(data))
    return out.getvalue()


def write_cb7(book: Book) -> bytes:
    """One solid LZMA2 block, as 7-Zip does, in chunks without compression (the pages already have it)."""

    def number(value: int) -> bytes:
        for extra in range(8):
            if value < 1 << (7 * (extra + 1)):
                first = (0xFF << (8 - extra)) & 0xFF | value >> (8 * extra)
                return bytes([first]) + (value & ((1 << (8 * extra)) - 1)).to_bytes(extra, "little")
        raise ValueError(value)

    entries = comic_entries(book)
    content = b"".join(data for _, data in entries)
    packed = bytearray()
    for at in range(0, len(content), 0x10000):
        block = content[at : at + 0x10000]
        packed += bytes([1 if at == 0 else 2]) + struct.pack(">H", len(block) - 1) + block
    packed.append(0)

    names = b"\0" + b"".join(name.encode("utf-16-le") + b"\0\0" for name, _ in entries)
    header = b"".join([
        b"\x01\x04",
        b"\x06", number(0), number(1), b"\x09", number(len(packed)), b"\x00",
        # One folder with one coder: LZMA2 (0x21), whose only property is a dictionary of 1 MB (16).
        b"\x07\x0b", number(1), b"\0", number(1), b"\x21\x21\x01\x10", b"\x0c", number(len(content)), b"\x00",
        b"\x08\x0d", number(len(entries)), b"\x09", *(number(len(data)) for _, data in entries[:-1]),
        b"\x0a\x01", *(struct.pack("<I", zlib.crc32(data)) for _, data in entries), b"\x00",
        b"\x00",
        b"\x05", number(len(entries)), b"\x11", number(len(names)), names, b"\x00",
        b"\x00",
    ])
    start = struct.pack("<QQI", len(packed), len(header), zlib.crc32(header))
    return b"7z\xbc\xaf\x27\x1c\0\x04" + struct.pack("<I", zlib.crc32(start)) + start + bytes(packed) + header


# One writer per extension: Book -> file bytes. New formats register here.
WRITERS = {".pdf": write_pdf, ".cbz": write_cbz, ".cb7": write_cb7, ".cbt": write_cbt}


def render(book: Book) -> bytes:
    return WRITERS[Path(book.path).suffix.lower()](book)


# --- Hostile files ------------------------------------------------------------------------------


def deflated_zeros(repeats: int) -> tuple[bytes, int]:
    """Deflate of zeros at the highest ratio there is (about 1000 to 1), and how many zeros it unpacks to."""
    bits = Bits()
    bits.value(1, 1)
    bits.value(2, 2)
    bits.value(286 - 257, 5)
    bits.value(0, 5)
    bits.value(18 - 4, 4)
    # Lengths of the codes that describe the codes, in the order of the format: 18 in one bit, 1 and 2 in two.
    for name in (16, 17, 18, 0, 8, 7, 9, 6, 10, 5, 11, 4, 12, 3, 13, 2, 14, 1):
        bits.value({18: 1, 1: 2, 2: 2}.get(name, 0), 3)
    one, two = (0b10, 2), (0b11, 2)

    def none(count: int) -> None:
        bits.code(0, 1)
        bits.value(count - 11, 7)

    # Literal 0 and the end in two bits, "258 bytes" in one, and the distance 1 in one.
    bits.code(*two), none(138), none(117), bits.code(*two), none(28), bits.code(*one), bits.code(*one)
    bits.code(0b10, 2)
    for _ in range(repeats):
        bits.value(0, 2)
    bits.code(0b11, 2)
    return bits.finish(), 1 + 258 * repeats


def malicious() -> dict[str, bytes]:
    page = comic_page(Book("", "Teste", 1, 200, 300, GREEN), 1)
    zeros, size = deflated_zeros((65 << 20) // 258 + 1)
    huge = png(40_000, 40_000, 1, [(0, 0, 0), (255, 255, 255)], deflate(b"\0" * 5001, 5001), 0)
    return {
        "caminho.cbz": zip_bytes([
            ZipItem("../../fora.png", page),
            ZipItem("/data/local/tmp/fora.png", page),
            ZipItem("1.png", page),
            ZipItem("2.png", b"/etc/hosts", mode=SYMLINK),
        ]),
        # 65 MB in one page, over the limit of 64.
        "bomba-bytes.cbz": zip_bytes([
            ZipItem("1.png", page),
            ZipItem("2.png", zeros, unpacked=(size, zlib.crc32(bytes(size)))),
        ]),
        "bomba-dimensoes.cbz": zip_bytes([ZipItem("1.png", page), ZipItem("2.png", huge)]),
    }


def expected_files() -> dict[Path, dict[str, bytes]]:
    return {LIBRARY: {book.path: render(book) for book in BOOKS}, MALICIOUS: malicious()}


def rar_sums(folder: Path) -> dict[str, str]:
    """SHA-256 of the RAR files that belong in [folder], by name."""
    lines = (line.split("  ", 1) for line in RAR_SUMS.read_text(encoding="utf-8").splitlines())
    return {path.split("/", 1)[1]: digest for digest, path in lines if path.startswith(f"{folder.name}/")}


def generate(folder: Path, files: dict[str, bytes]) -> None:
    for name, content in files.items():
        target = folder / name
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(content)
        print(f"gerado: {folder.name}/{name}")


def check(folder: Path, expected: dict[str, bytes]) -> list[str]:
    """Problems found: missing, different or unknown files (nothing but generated files may live here)."""
    problems = []
    # macOS may hand back decomposed accents ("a" + U+0301), so names are compared in NFC.
    found = {
        unicodedata.normalize("NFC", path.relative_to(folder).as_posix()): path
        for path in folder.rglob("*")
        if path.is_file() and path.name != ".DS_Store"
    }
    for name, content in expected.items():
        if name not in found:
            problems.append(f"faltando: {folder.name}/{name}")
        elif found[name].read_bytes() != content:
            problems.append(f"diferente do gerador: {folder.name}/{name}")
    sums = rar_sums(folder)
    for name, digest in sums.items():
        if name not in found:
            problems.append(f"faltando: {folder.name}/{name} (make_rar.py)")
        elif hashlib.sha256(found[name].read_bytes()).hexdigest() != digest:
            problems.append(f"diferente de rar.sha256: {folder.name}/{name}")
    unknown = found.keys() - expected.keys() - sums.keys()
    problems += [f"não vem do gerador: {folder.name}/{name}" for name in sorted(unknown)]
    return problems


def main() -> int:
    parser = argparse.ArgumentParser(description="Gera a biblioteca sintética de testes.")
    parser.add_argument("--check", action="store_true", help="só confere os arquivos, sem gravar nada")
    args = parser.parse_args()
    files = expected_files()
    if not args.check:
        for folder, content in files.items():
            generate(folder, content)
        return 0
    problems = [problem for folder, content in files.items() for problem in check(folder, content)]
    for problem in problems:
        print(problem, file=sys.stderr)
    if problems:
        print("Rode: python3 tools/fixtures/generate.py (os .cbr vêm de make_rar.py; veja o README)", file=sys.stderr)
        return 1
    print(f"{sum(len(content) + len(rar_sums(folder)) for folder, content in files.items())} fixtures conferidas.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
