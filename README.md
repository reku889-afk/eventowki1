# Eventówki (Paper 1.21.4, Java 21)

## Budowanie jara
Na komputerze z Javą 21 i Mavenem:

```
mvn clean package
```

Gotowy plik: `target/Eventowki-1.0.0.jar` -> wrzuć do `plugins/`.

## Komendy (uprawnienie `eventowki.admin`)
- `/eventowki give <gracz> <id> [ilość]`
- `/eventowki list`
- `/eventowki reload`

## ID przedmiotów
trident_rozbrojenia, zegarek, kiel_rybki, kolce_cienia, babelkowa_pilka,
rozdymka, babelkowa_sniezka, hak_pirata, usuwacz_pajeczyn

Wszystko (materiał, custom-model-data, nazwy, lore, enchanty, szanse, cooldowny,
czasy, procenty, wiadomości) jest w `plugins/Eventowki/config.yml`.
