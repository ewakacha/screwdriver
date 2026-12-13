import gzip, json, sqlite3, sys, pathlib
source, target = sys.argv[1:3]
pathlib.Path(target).parent.mkdir(parents=True, exist_ok=True)
db = sqlite3.connect(target)
db.executescript("DROP TABLE IF EXISTS entries; CREATE TABLE entries (word TEXT, lemma TEXT, pos TEXT, gloss TEXT, tags TEXT, source TEXT);")
from urllib.parse import quote
count = 0
with gzip.open(source, "rt", encoding="utf-8") as f:
    for line in f:
        entry = json.loads(line)
        if entry.get("lang_code") != "en":
            continue
        word = entry.get("word", "")
        if not word:
            continue
        url = "https://pl.wiktionary.org/wiki/" + quote(word, safe="")
        for sense in entry.get("senses", []):
            gloss = "; ".join(sense.get("glosses", []))
            if not gloss:
                continue
            tags = ", ".join(sense.get("tags", []))
            for form in {word, *(x.get("form", "") for x in entry.get("forms", []) if isinstance(x, dict))}:
                if form:
                    db.execute("INSERT INTO entries VALUES (?,?,?,?,?,?)", (form.casefold(), word, entry.get("pos", ""), gloss, tags, url))
                    count += 1
db.execute("CREATE INDEX entries_word ON entries(word)")
db.commit()
assert count > 10000, f"Unexpectedly small dictionary: {count}"
print("Dictionary rows:", count)
for word in ("moor", "went", "leaves"):
    print(word, db.execute("SELECT DISTINCT lemma,pos,gloss FROM entries WHERE word=? LIMIT 8", (word,)).fetchall())
db.close()
