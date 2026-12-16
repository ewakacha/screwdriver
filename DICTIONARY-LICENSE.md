# Dane słownikowe
Autorzy oryginału: Tadeusz Piotrowski, Zygmunt Saloni (FreeDict, https://freedict.org/).
Konwersja JSON i modyfikacje: Kamil Nowakowski.
Źródło i pełna licencja: dict-eng-pol-json-main.zip (README.md, LICENSE, dane JSON).
Dane i baza po przetworzeniu: GNU GPL v3 lub nowsza. Generator tools/build_dictionary.py również na GPL v3 lub nowszej. Zmiany: wybór znaczeń, indeks SQLite, uzupełnienie wybranych form.
ML Kit: https://developers.google.com/ml-kit/terms

## Mapa odmiany (oddzielna tabela forms)
UniMorph English: https://github.com/unimorph/eng (źródło według README: Wikipedia), CC BY-SA 3.0: https://creativecommons.org/licenses/by-sa/3.0/. Zmiany: odwrócenie par lemma–forma, normalizacja, filtrowanie według słownika, deduplikacja, uzupełnienie wybranych form. Tabela forms na CC BY-SA 3.0; oryginalny plik english-forms.tsv dostępny w artefakcie kompilacji. Cytowanie projektu: https://unimorph.github.io/.


## Uzupełnienia Screwdriver (0.11)
Własne krótkie polskie objaśnienia najczęstszych braków oraz ręczne pary odmian znajdują się w generatorze `tools/build_dictionary.py`. Objaśnienia są udostępniane na tej samej licencji GPL v3 lub nowszej co baza; pary odmian na CC BY-SA 3.0. Awaryjne reguły w aplikacji podają możliwą formę podstawową tylko przy braku wcześniejszego dopasowania.
