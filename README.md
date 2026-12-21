# XalLib

Bibliothèque Java 21, **sans dépendance runtime**, utilisée par les mods XalLauncher (XalOptimizer, XalVulkan).
Elle fournit le socle commun : JSON, configuration typée, registre de features, sécurité anti-crash, métriques, bus d'événements, journalisation et règles de compatibilité des mods.

> Licence : **PolyForm Shield 1.0.0** (voir [LICENSE.md](LICENSE.md) et [NOTICE](NOTICE)). Copyright Xaltar Studio.

## Modules

| Package | Rôle |
|---|---|
| `org.xaltar.xallib.json` | Parseur / écrivain JSON minimal (`Json`, `JsonObject`, `JsonArray`) |
| `org.xaltar.xallib.config` | Configuration typée (`XalConfig`) : schéma, validation, profils, migrations, clés inconnues préservées, sauvegarde atomique, listeners |
| `org.xaltar.xallib.feature` | Registre de features (`Feature`, `FeatureRegistry`) : dépendances, ordre topologique, isolation des erreurs, désactivation en cascade |
| `org.xaltar.xallib.safety` | Sentinelle anti-crash (`SafetyGuard`) : détecte un arrêt anormal et auto-désactive la dernière feature armée |
| `org.xaltar.xallib.metrics` | Statistiques locales par feature (`RollingStats`, `FeatureMetrics`, `MetricsRegistry`, rapports texte/Markdown) |
| `org.xaltar.xallib.event` | Bus d'événements typé avec priorités (`EventBus`) |
| `org.xaltar.xallib.log` | Journalisation par tags avec sinks (`XalLog`, `LogRecord`) |
| `org.xaltar.xallib.compat` | Classification des mods installés et résolution du mode graphique (`CompatResolver`) |
| `org.xaltar.xallib.io` | Écriture atomique de fichiers (`AtomicFiles`) |

## Prérequis

- JDK 21 ou plus récent pour compiler (`options.release = 21`).
- Aucune dépendance runtime. JUnit 5 uniquement pour les tests.

## Construire et tester

```powershell
./gradlew build
./gradlew test
```

## Utilisation rapide

```java
XalConfig config = new XalConfig(path, 1)
        .defineBoolean("f3Cache", true, "Cache the F3 debug screen")
        .defineInt("f3CacheMs", 250, 50, 2000, "Refresh interval in milliseconds")
        .defineProfile("performance", Map.of("f3Cache", true, "f3CacheMs", 500));
config.load();
if (config.getBoolean("f3Cache")) { /* ... */ }
config.save();
```

```java
FeatureRegistry registry = new FeatureRegistry();
registry.register(myFeature);
List<String> warnings = registry.start(List.of("f3Cache", "guiItemCache"));
```

```java
CompatResolver resolver = new CompatResolver(modRules, conflictRules);
CompatDecision decision = resolver.resolve(GraphicsMode.AUTO, "26.4.1", false, installedMods);
if (decision.isVulkan()) { /* enable Vulkan path */ }
```

## Version

`0.1.0` — voir [CHANGELOG.md](CHANGELOG.md).
