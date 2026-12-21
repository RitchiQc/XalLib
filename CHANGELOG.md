# Changelog

## 0.1.0

Première version de la bibliothèque.

- `json` : parseur / écrivain JSON sans dépendance (`Json`, `JsonObject`, `JsonArray`, `JsonParseException`).
- `config` : `XalConfig` typé (booléen, entier, décimal, chaîne, énumération), validation, profils, migrations de version, préservation des clés inconnues, sauvegarde atomique, listeners de changement.
- `feature` : `Feature` / `FeatureRegistry` avec dépendances, ordre topologique, détection de cycles, isolation des erreurs et désactivation en cascade.
- `safety` : `SafetyGuard` avec sentinelle anti-crash, auto-désactivation de la dernière feature armée, mode sûr et historique d'incidents.
- `metrics` : `RollingStats`, `FeatureMetrics`, `MetricsRegistry`, rapports texte et Markdown.
- `event` : `EventBus` typé avec priorités et isolation des erreurs.
- `log` : `XalLog` par tags avec sinks amovibles.
- `compat` : `ModClass`, `GraphicsMode`, `ModCompat`, `ConflictRule`, `CompatResolver` et comparaison de versions.
- `io` : `AtomicFiles`.
- Licence PolyForm Shield 1.0.0 + Required Notice, jar embarquant `LICENSE.md` et `NOTICE`.
