"""Check KOReader EN-PL in isolation, without building or signing an APK."""
import collections
import gzip
import html
import re
import struct
import sys
import zipfile

with zipfile.ZipFile(sys.argv[1]) as z:
    print("Archive:", [(x.filename, x.file_size) for x in z.infolist()])
    def read_suffix(suffix):
        matches = [n for n in z.namelist() if n.endswith(suffix)]
        assert len(matches) == 1, (suffix, matches)
        return z.read(matches[0])
    info = read_suffix(".ifo").decode("utf-8")
    print("Metadata:", info)
    names = z.namelist()
    body = gzip.decompress(read_suffix(".dict.dz")) if any(n.endswith(".dict.dz") for n in names) else read_suffix(".dict")
    idx = read_suffix(".idx")
    syn = read_suffix(".syn")
    assert "sametypesequence=h" in info
    entries = []
    exact = collections.defaultdict(list)
    p = 0
    while p < len(idx):
        end = idx.index(b"\0", p)
        word = idx[p:end].decode("utf-8")
        offset, size = struct.unpack_from(">II", idx, end+1)
        assert offset+size <= len(body)
        exact[word.casefold()].append(len(entries))
        entries.append((word, offset, size))
        p = end+9
    forms = collections.defaultdict(list)
    p = 0
    n = 0
    while p < len(syn):
        end = syn.index(b"\0", p)
        word = syn[p:end].decode("utf-8")
        (i,) = struct.unpack_from(">I", syn, end+1)
        assert i < len(entries)
        forms[word.casefold()].append(i)
        n += 1
        p = end+5
    def translations(i):
        _, off, size = entries[i]
        h = body[off:off+size].decode("utf-8")
        out = []
        for b in re.findall(r"<b>(.*?)</b>", h, flags=re.DOTALL):
            for gloss in html.unescape(re.sub(r"<[^>]*>", "", b)).split(", "):
                g = gloss.strip()
                if g and g not in out:
                    out.append(g)
        return out
    count = sum(bool(translations(i)) for i in range(len(entries)))
    print("Actual headwords:", len(entries), "with Polish translations:", count, "form mappings:", n)
    results = []
    for word in ["stingers","being","longer","left","dining","running","children","man's","brittleness","cried","differently","actions","addressed","folded","like","hand","against","rest","indifference","Isaiah","earlier"]:
        ids = list(dict.fromkeys(exact[word.casefold()] + forms[word.casefold()]))
        hits = [(entries[i][0], translations(i)[:3]) for i in ids if translations(i)]
        print("TEST", word, "=>", hits[:4] or ("only definition" if ids else "not found"))
        results.append(bool(hits))
    print("SAMPLE POLISH TRANSLATION COVERAGE", sum(results), "/", len(results))
    for filename in names:
        if filename.rsplit("/", 1)[-1].upper() in {"LICENSE","ATTRIBUTION","LICENSE.TXT","ATTRIBUTION.TXT"}:
            print("License material:", filename, z.read(filename).decode("utf-8", errors="replace")[:400])
