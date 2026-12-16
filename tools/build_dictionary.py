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

# Własne krótkie uzupełnienia najczęstszych braków i znaczeń.
# Nie zastępują danych FreeDict: dokładamy je przed dotychczasowymi.
common = {
    "be": "być; istnieć", "have": "mieć; posiadać; doświadczać",
    "do": "robić; wykonywać", "can": "móc; potrafić; puszka",
    "will": "wola; testament; chcieć; będzie (czas przyszły)",
    "would": "by; chciałby; dawniej zwykł", "might": "może; mógłby; siła",
    "go": "iść; jechać; odchodzić", "make": "robić; tworzyć; sprawiać",
    "come": "przyjść; przyjechać; zbliżać się", "take": "brać; zabierać; przyjmować",
    "get": "dostać; zdobyć; stać się; dotrzeć", "run": "biec; prowadzić; działać",
    "give": "dawać; podawać", "put": "kłaść; umieszczać; wkładać",
    "bring": "przynosić; przyprowadzać", "begin": "zaczynać; rozpoczynać",
    "keep": "trzymać; zachowywać; nadal robić", "hold": "trzymać; obejmować",
    "let": "pozwalać; wynajmować", "lie": "leżeć; kłamać; kłamstwo",
    "lose": "tracić; gubić; przegrywać", "draw": "rysować; ciągnąć; remis",
    "cut": "ciąć; kroić; cięcie", "rise": "wstawać; wznosić się; wzrost",
    "forget": "zapominać", "swim": "pływać", "win": "wygrywać; zdobywać",
    "cost": "kosztować; koszt", "blow": "dmuchać; wiać; cios",
    "hang": "wisieć; wieszać", "sweep": "zamiatać; przesuwać się",
    "strike": "uderzać; strajkować; strajk", "ring": "dzwonić; dzwonienie; pierścień",
    "die": "umierać; zgasnąć", "love": "kochać; miłość",
    "look": "patrzeć; wyglądać; spojrzenie", "use": "używać; zastosowanie",
    "work": "pracować; działać; praca; dzieło", "agree": "zgadzać się",
    "short": "krótki; niski", "long": "długi; długo; tęsknić",
    "new": "nowy", "well": "dobrze; zdrowy; studnia",
    "far": "daleko; odległy", "early": "wcześnie; wczesny",
    "hard": "twardy; trudny; ciężko", "little": "mały; niewiele",
    "few": "niewiele; kilka", "more": "więcej; bardziej",
    "most": "najwięcej; większość; najbardziej", "less": "mniej",
    "least": "najmniej; najmniejszy", "next": "następny; kolejny; potem",
    "asleep": "śpiący; we śnie", "awake": "obudzony; nieśpiący",
    "stinger": "żądło; narząd służący do żądlenia",
    "dining table": "stół jadalniany; stół do spożywania posiłków",
    "dining room": "jadalnia",
    "dining": "jadalny (np. dining table); jedzenie posiłku",
    "knife": "nóż", "person": "osoba", "woman": "kobieta", "man": "mężczyzna",
    "tooth": "ząb", "foot": "stopa", "mouse": "mysz", "goose": "gęś",
    "think": "myśleć; uważać; sądzić", "sleep": "spać; sen",
    "wake": "budzić (się); przebudzenie", "leave": "zostawiać; opuszczać; odjeżdżać",
}
for word, meaning in common.items():
    entries[word] = meaning.split("; ") + entries.get(word, [])

db = sqlite3.connect(target)
db.executescript("DROP TABLE IF EXISTS entries; CREATE TABLE entries (word TEXT, lemma TEXT, pos TEXT, gloss TEXT, tags TEXT, source TEXT);")
skip = set("a an the at".split())
for word, meanings in entries.items():
    if word not in skip:
        provenance = "Piotrowski+Saloni/FreeDict; Kamil Nowakowski"
        if word in common:
            provenance += "; uzupełnienie Screwdriver"
        db.execute("INSERT INTO entries VALUES (?,?,?,?,?,?)", (word, word, "", ", ".join(list(dict.fromkeys(meanings))[:4]), "", provenance))
db.execute("CREATE TABLE IF NOT EXISTS forms (word TEXT, lemma TEXT, PRIMARY KEY(word,lemma))")
db.execute("DELETE FROM forms")
pairs = set()
if len(sys.argv) > 3:
    with open(sys.argv[3], encoding="utf-8") as f:
        for line in f:
            cols = line.strip().split("\t")
            if len(cols) < 3:
                continue
            lemma, form = (v.casefold() for v in cols[:2])
            if lemma != form and lemma in entries and form:
                pairs.add((form, lemma))
    assert len(pairs) > 10000, len(pairs)

# Formy szczególnie częste i nieoczywiste, niezależne od mapy UniMorph.
for lemma, forms in {
    "be":"am is are was were been being", "go":"went gone going", "have":"had has having",
    "do":"did done does doing", "can":"could", "will":"would", "good":"better best",
    "well":"better best", "bad":"worse worst", "far":"farther farthest further furthest",
    "little":"less least", "much":"more most", "many":"more most",
    "long":"longer longest", "leave":"left leaving", "see":"saw seen seeing",
    "take":"took taken taking", "come":"came coming", "say":"said saying",
    "make":"made making", "get":"got gotten getting", "run":"ran running",
    "give":"gave given giving", "put":"putting", "bring":"brought",
    "begin":"began begun beginning", "keep":"kept", "hold":"held",
    "let":"letting", "lie":"lay lain lying lied", "lose":"lost",
    "draw":"drew drawn", "cut":"cutting", "rise":"rose risen rising",
    "forget":"forgot forgotten forgetting", "swim":"swam swum swimming",
    "win":"won winning", "cost":"costing", "blow":"blew blown",
    "hang":"hung hanged", "sweep":"swept", "strike":"struck stricken",
    "ring":"rang rung ringing", "die":"died dying", "dine":"dining dined",
    "sting":"stung stinging", "stinger":"stingers",
    "child":"children", "person":"people", "woman":"women", "man":"men",
    "mouse":"mice", "goose":"geese", "tooth":"teeth", "foot":"feet",
    "knife":"knives", "life":"lives", "know":"knew known",
    "think":"thought", "sleep":"slept sleeping", "wake":"woke woken waking",
    "write":"wrote written writing", "eat":"ate eaten", "drink":"drank drunk",
    "speak":"spoke spoken", "break":"broke broken", "choose":"chose chosen",
    "buy":"bought", "catch":"caught", "teach":"taught", "pay":"paid",
    "hear":"heard", "read":"reading", "sit":"sat sitting", "stand":"stood",
    "fall":"fell fallen", "feel":"felt", "find":"found", "tell":"told",
    "send":"sent", "build":"built", "understand":"understood",
    "drive":"drove driven", "fly":"flew flown", "wear":"wore worn",
    "stop":"stopped stopping", "try":"tries tried trying", "happy":"happier happiest",
}.items():
    if lemma in entries:
        pairs.update((form,lemma) for form in forms.split())
db.executemany("INSERT INTO forms VALUES (?,?)", sorted(pairs))
print("Inflection pairs:", len(pairs))
db.execute("CREATE INDEX entries_word ON entries(word)")
db.commit()
assert len(entries)>10000
for word, lemma in [("stingers","stinger"),("being","be"),("longer","long"),("left","leave"),("running","run"),("dining","dine"),("children","child")]:
    assert db.execute("SELECT 1 FROM forms JOIN entries ON forms.lemma=entries.word WHERE forms.word=? AND forms.lemma=?", (word,lemma)).fetchone(), (word,lemma)
print("Dictionary:",len(entries),"; checks OK")
db.close()
