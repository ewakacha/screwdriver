"""Generate a separate compact CC BY-SA 4.0 dictionary from KOReader en-pl.

Keep this dataset physically separate from the FreeDict/UniMorph database.
The upstream archive and its attribution are retained in the build artifact.
"""
import collections
import gzip
import html
import pathlib
import re
import sqlite3
import struct
import sys
import zipfile

source, target = map(pathlib.Path, sys.argv[1:3])
target.parent.mkdir(parents=True, exist_ok=True)

def norm(word):
    return " ".join(word.strip().replace("’", "'").casefold().split())

def unique_translations(block):
    out = []
    for b in re.findall(r"<b>(.*?)</b>", block, flags=re.DOTALL):
        for gloss in html.unescape(re.sub(r"<[^>]*>", "", b)).split(", "):
            g = " ".join(gloss.split())
            if g and g not in out:
                out.append(g)
    return out

def compact_translations(markup):
    # The upstream renderer uses one <div> per part of speech; only <b>
    # contains target-language translations. Retain several useful senses
    # across parts of speech, not the English definitions or examples.
    blocks = re.findall(r"<div(?:\s[^>]*)?>(.*?)</div>", markup, flags=re.DOTALL)
    groups = [unique_translations(b) for b in blocks]
    if not any(groups):
        groups = [unique_translations(markup)]
    out = []
    for i in range(max((len(g) for g in groups), default=0)):
        for group in groups:
            if i < len(group) and group[i] not in out:
                out.append(group[i])
                if len(out) >= 6:
                    return out
    return out

with zipfile.ZipFile(source) as z:
    def data(suffix):
        names = [name for name in z.namelist() if name.endswith(suffix)]
        assert len(names) == 1, (suffix, names)
        return z.read(names[0])
    meta = data(".ifo").decode("utf-8")
    assert "sametypesequence=h" in meta and "version=2.4.2" in meta
    idx = data(".idx")
    syn = data(".syn")
    body = gzip.decompress(data(".dict.dz")) if any(s.endswith(".dict.dz") for s in z.namelist()) else data(".dict")
    for filename in ("LICENSE", "ATTRIBUTION"):
        text = data("/" + filename)
        (target.parent / ("koreader-" + filename + ".txt")).write_bytes(text)

headwords = []
entries = collections.defaultdict(list)
p = 0
while p < len(idx):
    end = idx.index(b"\0", p)
    word = norm(idx[p:end].decode("utf-8"))
    offset, size = struct.unpack_from(">II", idx, end+1)
    assert offset+size <= len(body)
    headwords.append(word)
    p = end+9
    glosses = compact_translations(body[offset:offset+size].decode("utf-8"))
    if glosses and word:
        known = entries[word]
        for g in glosses:
            if g not in known and len(known) < 6:
                known.append(g)

forms = set()
p = 0
while p < len(syn):
    end = syn.index(b"\0", p)
    word = norm(syn[p:end].decode("utf-8"))
    (i,) = struct.unpack_from(">I", syn, end+1)
    assert i < len(headwords)
    lemma = headwords[i]
    p = end+5
    # The upstream synonym index also includes acronyms and phrasal aliases.
    # This application uses it as a morphology aid, not for acronym expansion.
    if word != lemma and len(word) > 1 and len(lemma) > 1 and " " not in word and " " not in lemma and lemma in entries:
        forms.add((word, lemma))

db = sqlite3.connect(target)
db.executescript("""
DROP TABLE IF EXISTS entries;
DROP TABLE IF EXISTS forms;
CREATE TABLE entries (word TEXT PRIMARY KEY, lemma TEXT NOT NULL, gloss TEXT NOT NULL);
CREATE TABLE forms (word TEXT, lemma TEXT, PRIMARY KEY(word,lemma));
""")
db.executemany("INSERT INTO entries VALUES (?,?,?)", ((w,w,", ".join(v)) for w,v in sorted(entries.items())))
db.executemany("INSERT INTO forms VALUES (?,?)", sorted(forms))
db.commit()
assert len(entries) > 95000, len(entries)
assert len(forms) > 150000, len(forms)
for word, lemma in [
    ("stingers","stinger"),("being","be"),("longer","long"),
    ("left","leave"),("cried","cry"),("actions","action"),
    ("addressed","address"),("folded","fold"),("children","child"),
]:
    assert db.execute("SELECT 1 FROM forms WHERE word=? AND lemma=?", (word,lemma)).fetchone(), (word,lemma)
for word in ("brittleness","differently","indifference","like","hand","against","rest","man"):
    assert db.execute("SELECT 1 FROM entries WHERE word=?", (word,)).fetchone(), word
# Ensure acronym have a nice day is not accidentally accepted as a lemma of hand.
assert not db.execute("SELECT 1 FROM forms WHERE word='hand' AND lemma='have a nice day'").fetchone()
for word in ("stingers","being","longer","left","dining","running","children","brittleness","cried","differently","actions","addressed","folded","like","hand","against","rest","indifference","man","earlier"):
    rows = db.execute("SELECT word,gloss FROM entries WHERE word=? UNION SELECT entries.word,gloss FROM forms JOIN entries ON entries.word=forms.lemma WHERE forms.word=?", (word,word)).fetchall()
    print("CHECK", word, rows[:4])
print("KOReader database:", len(entries), "Polish headwords;", len(forms), "filtered form pairs; checks OK")
db.close()
