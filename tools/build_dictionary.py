import json, sqlite3, sys, pathlib, zipfile
source, target = sys.argv[1:3]
pathlib.Path(target).parent.mkdir(parents=True, exist_ok=True)
entries = {}
with zipfile.ZipFile("dict-eng-pol-json-main.zip") as z:
    for name in z.namelist():
        if name.endswith("_final.json"):
            for item in json.loads(z.read(name)):
                word = item["word"].strip().casefold()
                meanings = [m.strip() for m in item.get("meaning", []) if isinstance(m, str) and m.strip()]
                if word and meanings:
                    entries.setdefault(word, []).extend(meanings)
db = sqlite3.connect(target)
db.executescript("DROP TABLE IF EXISTS entries; CREATE TABLE entries (word TEXT, lemma TEXT, pos TEXT, gloss TEXT, tags TEXT, source TEXT);")
skip = set("a an the at".split())
for word, meanings in entries.items():
    if word not in skip:
        db.execute("INSERT INTO entries VALUES (?,?,?,?,?,?)", (word, word, "", ", ".join(dict.fromkeys(meanings[:4])), "", "Piotrowski+Saloni/FreeDict; Kamil Nowakowski"))
for form, lemma, gloss in [
    ("left","leave","od leave: zostawić, opuścić"),
    ("went","go","od go: iść, jechać"),
    ("gone","go","od go: iść, jechać"),
    ("was","be","od be: być"),
    ("were","be","od be: być"),
    ("had","have","od have: mieć"),
    ("did","do","od do: robić"),
    ("took","take","od take: brać"),
    ("saw","see","od see: widzieć"),
    ("came","come","od come: przychodzić"),
    ("said","say","od say: mówić"),
    ("made","make","od make: robić, tworzyć"),
    ("could","can","od can: móc, potrafić")
]:
    db.execute("INSERT INTO entries VALUES (?,?,?,?,?,?)",(form,lemma,"",gloss,"","Screwdriver"))
db.execute("CREATE INDEX entries_word ON entries(word)")
db.commit()
assert len(entries)>10000
print("Dictionary:",len(entries))
db.close()
