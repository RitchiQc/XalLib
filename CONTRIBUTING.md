# Contribuer à XalLib

## Règles du projet

- **Clean-room** : ne copier aucun code d'un autre mod ou d'une autre bibliothèque (Polydium, PolyReflex, OneConfig, etc.). Les seules exceptions sont les composants sous licence MIT/Apache-2.0/BSD, alors crédités dans `THIRD_PARTY_NOTICES.md`.
- **Aucune dépendance runtime** : le jar publié ne doit dépendre que du JDK. Les dépendances de test (JUnit) sont autorisées.
- **Java 21** : le code est compilé avec `options.release = 21` et doit rester compatible Java 21 (pas d'API Java 22+).
- **Agnostique Minecraft** : aucun type Minecraft/Fabric/NeoForge dans ce dépôt.
- Chaque module public doit être couvert par des tests JUnit 5 (`src/test/java`).

## Vérifications avant commit

```powershell
./gradlew build
```

## Style

- 4 espaces, fins de ligne LF, encodage UTF-8 (voir `.editorconfig`).
- Messages d'API et de documentation en anglais dans le code ; le README et ce guide restent en français.
- Un changement de comportement = une entrée dans `CHANGELOG.md` et un incrément de version SemVer.
