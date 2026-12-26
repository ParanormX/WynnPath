# WynnVentory (Marktpreise)

Quellen (gelesen 21.12.2026): https://www.wynnventory.com/developer/api-key,
https://github.com/Wynnventory, https://github.com/Wynnventory/WynnVentory_Web/blob/main/docs/API_V2.md,
https://github.com/Wynnventory/WynnVentory_Web/blob/main/docs/openapi_v2.yaml
Nicht gelesen: `docs/api-v2-conventions.md` (dort vermutlich Rate-Limits).

## Was es ist
Community-Projekt: eigene Mod + Webseite. Die WynnVentory-Mod schickt anonymisiert Marktdaten, wenn
Spieler den Handelsmarkt ansehen. Wynncraft erlaubt WynnVentory (Regeln, 03.05.2025) **nur für Items,
die der Spieler selbst ansieht**. Betreiber nicht namentlich genannt (Discord @Aruloci, @Sirop).

## API v2
- Basis: `https://wynnventory.com/api/v2` (wir nutzen `https://www.wynnventory.com/api/v2/...`, funktioniert)
- Auth: `Authorization: Api-Key <key>` oder `X-API-Key: <key>`. Key über das Formular, Nur-Lese.
- `GET /market/items/{name}/price?shiny=false&tier=N`
- `GET /market/items/{name}/history/latest` (Scope read:market_archive)
- Felder (PriceStats): `lowest_price, highest_price, average_price, average_mid_80_percent_price,
  p50_price, average_p50_ema_price, total_count, unidentified_count, timestamp` (+ unidentified_*-Varianten).
- **Es gibt kein `moving_median` und kein `median`.** Der Median heißt `p50_price`, geglättet
  `average_p50_ema_price`.
- Fehler: `{"error": {"code", "message", "details"}}`, Codes u. a. `missing_api_key`, `invalid_api_key`,
  `missing_scope`, `not_found`.
- Nutzungsbedingungen: keine Seite gefunden. README: Dev-Keys geheim halten, nur für Entwicklung.
  Es gibt Dev-Keys und Mod-Keys (Mod-Keys nur für freigegebene Routen) – Unterschied nicht dokumentiert.

## Folgen für WynnPfad
- Behoben in 0.26.0: `Prices.java` suchte `moving_median`/`median` und fiel darum auf den 80-%-Durchschnitt zurück. Jetzt
  `p50_price`, dann `average_p50_ema_price`, dann die `unidentified_*`-Felder. Feldnamen in echten Antworten im Spiel-Log
  vom 22.12.2026 bestätigt [Sicher].
- Für eine Veröffentlichung der Mod: bei WynnVentory nach einem Mod-Key bzw. Erlaubnis fragen, statt dass
  jeder Spieler einen Dev-Key anlegt.
