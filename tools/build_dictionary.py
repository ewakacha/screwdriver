import json, sqlite3, sys, pathlib, zipfile
source, target = sys.argv[1:3]
pathlib.Path(target).parent.mkdir(parents=True, exist_ok=True)
entries = {}
with zipfile.ZipFile(source) as z:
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
db.execute("CREATE TABLE IF NOT EXISTS forms (word TEXT, lemma TEXT, PRIMARY KEY(word,lemma))")
db.execute("DELETE FROM forms")
pairs = set()
with open(sys.argv[3], encoding="utf-8") as f:
    for line in f:
        cols = line.strip().split("\t")
        if len(cols) < 3:
            continue
        lemma, form = (v.casefold() for v in cols[:2])
        if lemma != form and lemma in entries and form:
            pairs.add((form, lemma))
for lemma, forms in {
    "be":"am is are was were been being", "go":"went gone", "have":"had has",
    "do":"did done does", "can":"could", "good":"better best", "bad":"worse worst",
    "long":"longer longest", "leave":"left", "see":"saw seen", "take":"took taken",
    "come":"came", "say":"said", "make":"made"
}.items():
    if lemma in entries:
        pairs.update((form,lemma) for form in forms.split())
assert len(pairs) > 10000, len(pairs)
db.executemany("INSERT INTO forms VALUES (?,?)", sorted(pairs))
print("Inflection pairs:", len(pairs))
db.execute("CREATE INDEX entries_word ON entries(word)")
db.commit()
assert len(entries)>10000
print("Dictionary:",len(entries))
db.close()
