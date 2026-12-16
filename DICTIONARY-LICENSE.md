# Dane słownikowe
Autorzy oryginału: Tadeusz Piotrowski, Zygmunt Saloni (FreeDict, https://freedict.org/).
Konwersja JSON i modyfikacje: Kamil Nowakowski.
Źródło i pełna licencja: dict-eng-pol-json-main.zip (README.md, LICENSE, dane JSON). Od wersji 0.14 oryginalne README i LICENSE są także dołączone do APK jako freedict-ATTRIBUTION.txt i freedict-LICENSE.txt.
Dane i baza po przetworzeniu: GNU GPL v3 lub nowsza. Generator tools/build_dictionary.py również na GPL v3 lub nowszej. Zmiany: wybór znaczeń, indeks SQLite, uzupełnienie wybranych form.
ML Kit: https://developers.google.com/ml-kit/terms

## Mapa odmiany (oddzielna tabela forms)
UniMorph English: https://github.com/unimorph/eng (źródło według README: Wikipedia), CC BY-SA 3.0: https://creativecommons.org/licenses/by-sa/3.0/. Zmiany: odwrócenie par lemma–forma, normalizacja, filtrowanie według słownika, deduplikacja, uzupełnienie wybranych form. Tabela forms na CC BY-SA 3.0; oryginalny plik english-forms.tsv dostępny w artefakcie kompilacji. Cytowanie projektu: https://unimorph.github.io/.


## Uzupełnienia Screwdriver (0.11)
Własne krótkie polskie objaśnienia najczęstszych braków oraz ręczne pary odmian znajdują się w generatorze `tools/build_dictionary.py`. Objaśnienia są udostępniane na tej samej licencji GPL v3 lub nowszej co baza; pary odmian na CC BY-SA 3.0. Awaryjne reguły w aplikacji podają możliwą formę podstawową tylko przy braku wcześniejszego dopasowania.

## Główna baza KOReader EN–PL (0.12)
* Projekt: Daniel Gregorini, **koreader-dicts**, https://github.com/DanielGregorini/koreader-dicts
* Wydanie v1.3.0: https://github.com/DanielGregorini/koreader-dicts/releases/tag/v1.3.0
* Archiwum: https://github.com/DanielGregorini/koreader-dicts/releases/download/v1.3.0/en-pl.zip (SHA-256: 6596080d6081b1727b96991e54a61629c9f1282da460dd550d35311fc7e0bea4).
* Źródła: Princeton WordNet 3.0, plWordNet przez Open Multilingual WordNet 1.4, angielski Wikisłownik przez Kaikki.org/Wiktextract (Tatu Ylönen).
* Licencja bazy: Creative Commons Attribution-ShareAlike 4.0 International, https://creativecommons.org/licenses/by-sa/4.0/.
* Zmiany Screwdriver: wybór maksymalnie sześciu polskich odpowiedników z różnych części mowy; pominięcie definicji, wymowy i przykładów; normalizacja i deduplikacja haseł; filtrowanie mapy odmienionych form; konwersja do SQLite.
* Dane KOReader są przechowywane oddzielnie w `koreader.db` i udostępniane na CC BY-SA 4.0. Oryginalne `koreader-LICENSE.txt` i `koreader-ATTRIBUTION.txt` są w zasobach APK oraz w osobnym artefakcie kompilacji razem z archiwum źródłowym i generatorem.
* Dotychczasowy słownik FreeDict i mapa UniMorph zachowują własne licencje oraz oddzielną bazę.
