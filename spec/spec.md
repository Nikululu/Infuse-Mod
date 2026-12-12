# Spezifikation: Infuse für Minecraft Fabric 26.4

| Feld | Wert |
|---|---|
| Version | 1.0 |
| Datum | 2026-12-12 |
| Status | Entwurf zur Umsetzung freigegeben (Scope-Entscheidung delegiert) |
| Ausgangsauftrag | „Ich will, dass du diese Mod: https://github.com/PluginMart/Infuse in Minecraft Fabric 26.4 anpasst und auf meinem VPS Server laufen lässt" |
| Ergebnis | Fabric-Server-Mod `infuse`, lauffähig auf einem VPS, funktional gleichwertig zum Paper-Plugin Infuse 2.4.5 |

---

## 1. Ziel

Das Paper-Plugin **Infuse** (PluginMart/Infuse, GPLv3) wird als **Fabric-Server-Mod für Minecraft 26.4** neu implementiert und auf einem VPS als produktiver Server betrieben.

Wichtig: Es handelt sich **nicht** um eine „Anpassung", sondern um eine **Portierung** von der Bukkit/Paper-API auf die Fabric-/Mojang-API. Die Spiellogik (Effekte, Rezepte, Rituale, Cooldowns, Trust) bleibt erhalten, die Plattform-Technik wird ersetzt.

## 2. Ausgangslage (verifiziert am 2026-12-12)

### 2.1 Quellprojekt

| Merkmal | Befund |
|---|---|
| Repository | https://github.com/PluginMart/Infuse, Branch `main`, `version=2.4.5`, `channel=beta` |
| Typ | **Paper-Plugin** (`paperweight.userdev`, `run-paper`, `plugin.yml`) |
| Umfang | 76 Java-Dateien, 14 Kern-Effekte + Extra-Effekte (`Apophis`, `Thief`) |
| Quell-Versionen | `minecraftVersion=1.21.11`, `javaVersion=25`, `api-version: '1.21.4'` |
| NMS-Interna | `Emerald`, `Apophis`, `Strength` greifen auf CraftBukkit/NMS zu → müssen neu geschrieben werden |
| Externe Hooks (softdepend) | PlaceholderAPI, WorldGuard, BetterTeams, packetevents |
| Persistenz | `config.yml`, `recipes.yml`, `lang/*.yml`, `data/playerdata.yml`, `data/ApophisPlayers/<uuid>.yml` |
| Item-State | `PersistentDataContainer` (Effekt-Items) |
| Resource Pack | separat („InfusePack"), Auto-Install per URL |
| Lizenz | **GPL-3.0** → Port ist ebenfalls GPL-3.0, Quellcode-Veröffentlichungspflicht |
| Autoren | CatAdmirer, TurboJax, duff_mans_jnr (Contributors: RealKai295, melut42) |

### 2.2 Zielplattform (verifiziert gegen Minecraft-Meta und Modrinth)

| Komponente | Version | Quelle |
|---|---|---|
| Minecraft | **26.4** (Release, 2026-12-08) | Mojang Version Manifest |
| Java | **25** (`java-runtime-epsilon`, majorVersion 25) | Mojang Version Manifest |
| Fabric Loader | **0.20.1** (stable) | meta.fabricmc.net |
| Fabric API | **0.169.3+26.4.1** | Modrinth |
| LuckPerms (Fabric) | **v5.5.95-fabric** | Modrinth |
| Placeholder API (Patbox) | **3.3.0+26.4** | Modrinth |
| packetevents (Fabric) | **2.15.0+fabric** | Modrinth |
| CommandKeys | **3.105.0-beta.2+26.4** | Modrinth |

Konsequenz: Das Ziel ist technisch machbar. Alle vier Bukkit-Hooks haben einen Fabric-Ersatz — **außer WorldGuard** (kein Regionenschutz-Mod für 26.4 gefunden) und **BetterTeams** (kein Äquivalent) → siehe §7.

## 3. Scope

### 3.1 In Scope

1. Portierung aller **Kernfunktionen**: 14 Effekte, Crafting-GUI, Rezepte, Rituale, Cooldowns, Augmented-Effekte, Effekt-Drops, Hit-Counter, Trust-System, Commands, Permissions, Konfiguration.
2. **Ersatz** der Plattform-Abhängigkeiten: Permissions via LuckPerms/Fabric-Permissions-API, Platzhalter via Placeholder API (optional), Paket-Handling via packetevents, Regionenschutz als eigene Konfig-Logik.
3. **Optionale Hooks** (Mod vorhanden → Feature aktiv, sonst sauberer Fallback ohne Fehler): Placeholder API, packetevents, CommandKeys.
4. **Datenmigration**: Import bestehender `playerdata.yml`/`recipes.yml`/`config.yml`, falls ein Altbestand übergeben wird.
5. **VPS-Deployment**: Build-Pipeline, Server-Einrichtung, systemd-Service, Backups, Dokumentation.

### 3.2 Out of Scope (bewusst nicht enthalten)

- Bukkit/Paper-Kompatibilität (kein Single-Source-Build für beide Plattformen).
- Client-Mod (Spieler brauchen **keine** Client-Installation; Resource Pack optional).
- 1:1-Ersatz für WorldGuard-Regionsschutz und BetterTeams-Teams (siehe §7.3/§7.4).
- Neue Gameplay-Features über Infuse 2.4.5 hinaus.
- Multi-Server-/Proxy-Verbund (Velocity/BungeeCord), Cross-Server-Sync.
- Bedrock-/Geyser-Support.

## 4. Technische Zielvorgaben

| Vorgabe | Wert |
|---|---|
| Mod-ID | `infuse` |
| Mod-Version | `3.0.0+fabric-26.4` |
| Ziellaufzeit | Dedicated Server (Fabric), **server-side only** |
| Environment | `"environment": "*"` in `fabric.mod.json`, aber nur Server-Klassen aktiv |
| Java | 25 (Toolchain + `--release 25`) |
| Buildsystem | Gradle (Kotlin DSL) + Fabric Loom |
| Mappings | Mojang (offiziell), da NMS-nahe Logik benötigt wird; Alternativ Yarn — Entscheidung fällt in M1 |
| Mixin-Nutzung | Nur wo Vanilla-Verhalten ersetzt werden muss (Brewing-Stand-Interaktion, Item-Nutzung, Todes-Drops) |
| Abhängigkeit Fabric API | `>=0.169.3+26.4` |
| Datenablage | `config/infuse/` als Welt-unabhängiger Ordner im Serververzeichnis |

## 5. Architektur

### 5.1 Modulstruktur (Paket `com.catadmirer.infuse`, Mappings aus dem Original übernommen)

```
infuse/
├── InfuseMod                     # ModInitializer, Lifecycle
├── config/                       # MainConfig, RitualConfig (Gson, JSON)
├── effects/                      # 14 Effekte + InfuseEffect-Basis
├── extraeffects/                 # Apophis, Thief (NMS-frei neu geschrieben)
├── managers/                     # EffectManager, RecipeManager, DataManager, RitualManager, CooldownManager
├── commands/                     # Brigadier-Commands inkl. Permissions
├── listeners/                    # UseBlock, UseItem, PlayerJoin, Death, Damage, ServerTick
├── inventories/                  # Crafting-GUI als ScreenHandler (vanilla-kompatibel)
├── util/                         # ItemUtil, MessageTranslator, trust/, regions/
└── compat/                       # optionale Hooks: placeholders, packetevents, commandkeys
```

### 5.2 API-Mapping Bukkit → Fabric

| Bukkit/Paper | Fabric/Mojang |
|---|---|
| `JavaPlugin`/`Listener` | `ModInitializer` + `ServerLifecycleEvents` |
| `PlayerInteractEvent` | `UseBlockCallback` / `UseItemCallback` |
| `Inventory`/`InventoryHolder` | `SimpleInventory` + `ScreenHandler` (`GenericContainerScreenHandler`) |
| `ItemStack` + `PersistentDataContainer` | `ItemStack` + `NbtComponent`-Custom-Data (`minecraft:custom_data`) |
| `Scheduler` | `ServerTickEvents.END_SERVER_TICK` + eigener Task-Queue (tick-basiert) |
| `plugin.yml`-Commands | Brigadier (`CommandRegistrationCallback`) + Permissions-Provider (§7.1) |
| `config.yml` (YAML) | `config/infuse/config.json` (Gson), Migration liest YAML |
| `PlaceholderAPI` | `Placeholder API`-Mod, optional |
| `WorldGuard` | eigene Zonen-/Dimensions-Sperrliste (§7.3) |
| `BetterTeams` | eigenes Trust-System (§7.4) |
| `packetevents` (Bukkit) | `packetevents` Fabric-Platform |
| `sendResourcePack` | Vanilla `server.properties` (`resource-pack`, `resource-pack-sha1`, `resource-pack-prompt`) |
| NMS-Pakete | Mojang-Klassen (z. B. `ClientboundSetEntityDataPacket`) |

**Threading-Regel:** Jede Gameplay-Mutation läuft im Server-Thread (Main Thread). Keine asynchronen Zugriffe auf Welt-/Inventar-Zustände. Ausnahmen: Datei-I/O, HTTP-Webhooks, Update-Check → eigener Executor mit Rückmarschallierung.

## 6. Funktionale Anforderungen mit Akzeptanzkriterien

Legende: **F** = funktionale Anforderung, **AK** = Akzeptanzkriterium (testbar).

### F-01 Effekt-Items
Spieler können Effekt-Items tragen, im Offhand halten und über Tasten/Commands aktivieren. Effekte sitzen in zwei Slots (1 = links/`l`, 2 = rechts/`r`).
**AK:** Ein Effekt-Item verliert seinen Effekt nicht über Restart, Inventar-Shift, Drop/Aufheben oder Tod (gemäß Konfiguration).

### F-02 Effekt-Aktivierung
`/lspark`, `/rspark`, `/ldrain`, `/rdrain`, `/swap` sowie Offhand-Interaktion (Sneak + Rechtsklick) bzw. CommandKeys-Shortcuts aktivieren Slot 1/2.
**AK:** Aktivierung nur bei vorhandenem Effekt, respektiert Cooldown, sendet lokalisierte Rückmeldung.

### F-03 Cooldowns
Jeder Effekt hat Cooldown; Augmented-Varianten haben die Hälfte. Anzeige als Item-Countdown und/oder Actionbar.
**AK:** Cooldown überlebt Relog und Server-Restart (persistiert), `/infuse cooldown <player>` setzt zurück.

### F-04 Crafting-GUI
Brewing-Stand-Interaktion öffnet das Infuse-Crafting-GUI (Brewing-Stand wird nicht mehr als Vanilla-Braustand verwendet, sofern `brewing_gui: true`).
**AK:** Rechtsklick auf Brewing-Stand öffnet das GUI mit korrekten Rezepten; Schließen hinterlässt keine Dupe-/Lost-Item-Zustände.

### F-05 Rezepte
Rezepte werden aus `recipes.yml` (Migration) bzw. `recipes.json` geladen, inkl. Vanilla-Item-Zutaten und Zutat-Mengen.
**AK:** Jedes der 14 Effekte ist gemäß Rezept craftbar; fehlerhafte Rezeptdefinition führt zu Log-Warnung, nicht zu Crash.

### F-06 Augmented-Effekte & Rituale
Der erste Craft eines Effekt-Typs ist Augmented und startet ein Ritual (Dauer konfigurierbar, Standard 600 s; Ender 3600 s). Ritual-Ort wird gebroadcastet, optional Beacon-Strahl, Immortal-Brewing-Stand gemäß Konfig.
**AK:** Ritual läuft ohne Spielerinteraktion ab; nach Ablauf ist der Effekt abholbar; `/infuse reload` bricht laufende Rituale nicht ab; Server-Restart überführt laufende Rituale in einen konsistenten Zustand (fortsetzen oder sauber abbrechen, konfigurierbar).

### F-07 Effekt-Drops
Bei Tod wird gemäß `effect_drops` (`random`/`prefer_1`/`prefer_2`/`only_1`/`only_2`/`none`) und `drop_on_natural_death` gedroppt.
**AK:** Alle sechs Modi verhalten sich wie dokumentiert; keine Duplikate bei gleichzeitigem PvP-Kill.

### F-08 Hit-Counter
Trefferzähler pro Ziel mit Decay (`hit_counter_decay_seconds`, Standard 15) für „On-10-Hits"-Fähigkeiten.
**AK:** Zähler erhöht sich pro Treffer, verfällt nach Ablauf, ist pro Ziel isoliert.

### F-09 Trust-System
`/trust <player>`, `/untrust <player>`, `/infuse getTrusted` verwalten Vertrauenslisten (Effekte wirken nicht auf Getrustete).
**AK:** Trust-Liste persistiert, funktioniert offline (UUID-basiert), Effekte überspringen Getrustete.

### F-10 Effekt-Implementierungen (14)
`Emerald`, `Ender`, `Feather`, `Fire`, `Frost`, `Haste`, `Heart`, `Invis`, `Ocean`, `Regen`, `Speed`, `Strength`, `Thunder` (+ Basis-Effekt-Klasse) sowie Extra-Effekte `Apophis`, `Thief`.
**AK:** Jede Ability ist auslösbar, hat sichtbare Wirkung und Cooldown; `Strength`, `Emerald`, `Apophis` funktionieren ohne NMS-Zugriff (neu implementiert).

### F-11 Commands
`/infuse` (`help`, `gui`, `reload`, `reroll`, `recipes`, `giveEffect`, `setEffect`, `clearEffects`, `getTrusted`, `cooldown`, `controls`), `/lspark`, `/rspark`, `/ldrain`, `/rdrain`, `/swap`, `/trust`, `/untrust`, `/draw`.
**AK:** Jeder Command existiert, autorisiert korrekt, liefert deutsche/englische Lokalisierung, Fehleingaben erzeugen Usage-Hinweis.

### F-12 Permissions
Alle 17 Permissions aus `plugin.yml` (`infuse.*`) werden über `fabric-permissions-api` abgefragt.
**AK:** Mit LuckPerms gesetzte Rechte wirken; ohne Permissions-Provider greift OP-Level-Fallback identisch zu `default: op`/`true`.

### F-13 Lokalisierung
`en_US`, `tr`, `ru`, `es`; überschreibbar über `config/infuse/lang/<locale>.json`.
**AK:** Sprachwechsel per Konfiguration wirkt ohne Neustart (`/infuse reload`).

### F-14 Resource Pack (optional)
Automatische Auslieferung eines Server-Resource-Packs, wenn URL gesetzt (`prompt`/`enabled`).
**AK:** Bei gesetzter HTTPS-URL erhalten Spieler den Prompt; ohne URL keine Fehlermeldung.

### F-15 Webhooks (optional)
Discord-Webhook beim Craft/Broadcast, asynchron, mit Timeout und Fehler-Logging.
**AK:** Fehlgeschlagener Webhook blockiert den Server-Tick nicht (nachweisbar über Tick-Zeit-Test).

### F-16 Konfiguration & Reload
`/infuse reload` lädt Konfiguration und Rezepte neu.
**AK:** Reload bei laufendem Betrieb ohne Datenverlust; ungültige Werte → Default + Warnung.

## 7. Ersatz der Plattform-Abhängigkeiten

### 7.1 Permissions
- Ziel: Fabric Permissions API (v0, `me.lucko:fabric-permissions-api`) + LuckPerms-Fabric als Provider.
- **Verifikationsschritt M1:** Artefakt- und Maven-Koordinaten bestätigen (Host war bei Spec-Erstellung nicht auflösbar). Falls nicht verfügbar: eigener `PermissionProvider` mit LuckPerms-Anbindung oder reinem OP-Fallback.
- Mapping: `default: op` → OP-Level 2, `default: true` → alle Spieler.
- **Fallback:** Ist kein Provider installiert, wird der OP-Status des Servers verwendet.

### 7.2 Platzhalter
- `Placeholder API` (Patbox, 3.3.0+26.4) optional.
- Ersetzt Bukkit-Placeholder in lokalisierbaren Texten (`%infuse_…%`).
- Ohne Mod: Platzhalter bleiben als Rohtext stehen, Log-Hinweis einmalig.

### 7.3 Regionenschutz (Ersatz für WorldGuard)
Kein WorldGuard-Port für 26.4 verfügbar. Ersatz durch eigene, testbare Logik:
- `regions.disabled_dimensions`: Liste von Dimensions-IDs, in denen Rituale/Effekte gesperrt sind.
- `regions.blocked_zones`: Rechteck-Zonen (Welt, x1/y1/z1, x2/y2/z2) mit Flags `no-ritual`, `no-effect`.
- `regions.protect_claims`: optionaler Hook-Punkt (leere Implementierung), damit später ein Claim-Mod angebunden werden kann.
**AK:** Effekt in gesperrter Zone → Blockierung mit Meldung, kein Crash, keine Teilanwendung.

### 7.4 Teams (Ersatz für BetterTeams)
Das Plugin besitzt bereits ein eigenes `TrustManager`-Interface mit `BetterTeamsTrustManager`-Implementierung. Auf Fabric wird **nur** der eigene `LocalTrustManager` verwendet; das Interface bleibt für spätere Anbindungen erhalten.

### 7.5 Client-Input (CommandKeys)
- CommandKeys existiert für 26.4 (`3.105.0-beta.2+26.4`) und bleibt als optionale Client-Mod-Anbindung erhalten.
- **Default:** Offhand-Aktivierung (kein Client-Mod nötig). `controls`-Command schaltet um.

### 7.6 Pakete (packetevents)
- Nur nutzen, wenn ein Effekt tatsächlich clientseitige Pakete benötigt (z. B. Apophis-Disguise/Skin).
- Fehlt packetevents → Feature deaktiviert sich selbst, Rest des Mods läuft.

## 8. Daten, Persistenz und Migration

| Datei (neu) | Inhalt | Quelle (alt) |
|---|---|---|
| `config/infuse/config.json` | Alle Config-Keys aus `config.yml` | `config.yml` |
| `config/infuse/recipes.json` | Rezeptdefinitionen | `recipes.yml` |
| `config/infuse/data/playerdata.json` | Slots, Cooldowns, Trust-Listen, Hit-Counter | `data/playerdata.yml` |
| `config/infuse/data/apophis/<uuid>.json` | Apophis-Disguise-Zustand | `data/ApophisPlayers/<uuid>.yml` |
| `config/infuse/lang/<locale>.json` | Übersetzungen | `lang/base/*.yml` |

- **Schreibstrategie:** atomar (Temp-Datei + Move), alle 5 Minuten dirty-Save + bei Logout + bei Server-Stop.
- **Migration:** Einmaliger Import beim ersten Start, wenn Altdateien vorhanden sind; Original bleibt als `.bak` liegen. Nicht migrierbare Felder werden geloggt, nicht verworfen.
- **Schema-Version** in jeder Datei (`"schemaVersion": 1`) für spätere Migrationen.
- **Item-State:** Effekt-Daten im `minecraft:custom_data`-Tag des ItemStacks, damit Items Welt-/Server-übergreifend gültig bleiben.

## 9. Deployment auf dem VPS

### 9.1 Annahmen (⚠️ vom Auftraggeber zu bestätigen, Defaults sind gesetzt)

| Parameter | Annahme / Default |
|---|---|
| Betriebssystem | Debian 12 oder Ubuntu 24.04 LTS |
| Java | Temurin 25 (headless) |
| RAM | min. 4 GB, empfohlen 8 GB; `-Xmx` = 60 % des RAM |
| CPU | 2 vCPU min. |
| Servertyp | Dedicated Fabric-Server (Vanilla-Launcher), kein Proxy |
| Welt | **frische Welt** (keine Migration von Bestandsdaten) |
| Port | 25565/TCP (ggf. abweichend wegen Rechtevergabe < 1024) |
| Dienstverwaltung | `systemd`-Unit `minecraft-infuse.service` |
| Backups | täglich 04:00, `tar.gz` der Welt + `config/infuse/`, 7 Tage Aufbewahrung |
| Whitelist | aktiv, `online-mode=true` |
| Ressourcen-Pack | HTTPS-URL, extern gehostet (nicht über den MC-Port) |
| Domain | optional; IP reicht |

### 9.2 Ablauf (muss in `DEPLOY.md` dokumentiert und reproduzierbar sein)

1. Java 25 installieren, eigener Systembenutzer `minecraft`, Verzeichnis `/srv/minecraft`.
2. Fabric-Server 26.4 mit Loader 0.20.1 installieren.
3. `fabric-api`, `infuse`-Jar und optional `luckperms`, `placeholder-api`, `packetevents` nach `mods/`.
4. `eula.txt` bestätigen, `server.properties` setzen (Port, Whitelist, View-Distance, Simulation-Distance).
5. `config/infuse/` mit Produktionskonfiguration befüllen.
6. systemd-Unit + Restart-Policy + Logrotate.
7. Firewall (ufw): nur 25565 und SSH freigeben.
8. Smoke-Test (§11) und Abnahme-Protokoll.

### 9.3 Update-Prozess
Neue Jar nach `mods/` → `systemctl restart` → Smoke-Test. Rollback: vorherige Jar aus `mods_backup/` zurückkopieren.

## 10. Nicht-funktionale Anforderungen

| ID | Anforderung |
|---|---|
| N-01 | **Performance:** Mit 20 Spielern und 10 gleichzeitig aktiven Effekten bleibt der Server bei ≥ 19,5 TPS (20 Ticks gemittelt über 5 Min). |
| N-02 | **Tick-Budget:** Eigene Tick-Arbeit ≤ 2 ms/Tick im Durchschnitt bei Volllast. |
| N-03 | **Robustheit:** Kein Effekt, Command oder Reload darf den Server-Thread mit einer Exception beenden; Fehler werden gefangen und geloggt. |
| N-04 | **Persistenz:** Kein Datenverlust bei `SIGTERM` (Shutdown-Hook flusht). |
| N-05 | **Startzeit:** Mod-Init ≤ 2 s zusätzlich. |
| N-06 | **Speicher:** Keine Leaks über 24 h Laufzeit (Heap stabil nach GC). |
| N-07 | **Konfig-Fehler:** Ungültige Konfiguration führt zu Warnung + Default, nie zu Crash. |
| N-08 | **Logging:** Alle Fehler mit Kontext (Spieler, Effekt, Command), kein Log-Spam im Normalbetrieb. |

## 11. Testplan und Abnahmekriterien (Definition of Done)

### 11.1 Szenario-Tests (manuell, auf Testserver)

| ID | Szenario | Erwartung |
|---|---|---|
| T-01 | Serverstart ohne Config | Defaults werden erzeugt, keine Fehler |
| T-02 | Brewing-Stand rechtsklicken | Infuse-GUI öffnet |
| T-03 | Effekt craften (erster Typ) | Augmented-Effekt + Ritualstart + Broadcast |
| T-04 | Ritual 600 s abwarten | Effekt abholbar, Beacon endet |
| T-05 | `/lspark` mit Effekt | Ability wirkt, Cooldown startet |
| T-06 | `/lspark` im Cooldown | Meldung, keine Wirkung |
| T-07 | Relog im Cooldown | Cooldown läuft korrekt weiter |
| T-08 | Server-Restart im Cooldown | Cooldown persistent |
| T-09 | Effekt-Item droppen/aufheben | Effekt bleibt erhalten |
| T-10 | PvP-Kill mit `effect_drops: random` | Genau ein Effekt gedroppt |
| T-11 | `/trust` + Effekt auf Getrusteten | Keine Wirkung auf Getrusteten |
| T-12 | Effekt in gesperrter Zone | Blockiert mit Meldung |
| T-13 | `/infuse reload` im Betrieb | Kein Datenverlust, Rituale laufen weiter |
| T-14 | Fehlender Permissions-Provider | OP-Fallback greift |
| T-15 | Webhook-URL ungültig | Kein TPS-Einbruch, Fehler geloggt |
| T-16 | 20 Spieler, 10 Effekte, 5 Min | TPS ≥ 19,5 |

### 11.2 Definition of Done

- [ ] Mod baut reproduzierbar (`./gradlew build`) und startet auf Fabric 26.4 mit Java 25.
- [ ] Alle F-01…F-16 erfüllt, T-01…T-16 bestanden und protokolliert.
- [ ] N-01…N-08 nachgewiesen (TPS-Messung dokumentiert).
- [ ] `DEPLOY.md` vorhanden und von einer frischen VM aus befolgbar.
- [ ] Quellcode öffentlich unter GPL-3.0 mit Attribution (siehe §12).
- [ ] Keine NMS-/CraftBukkit-Referenzen mehr im Code.
- [ ] Konfigurationsreferenz vollständig dokumentiert (alle Keys, Defaults, Wirkung).

## 12. Rechtliches

- Lizenz des Originals: **GPL-3.0** → Der Port wird unter **GPL-3.0** veröffentlicht; Quellcode muss für Serverbetreiber verfügbar sein.
- Attribution: Nennung von CatAdmirer, TurboJax, duff_mans_jnr, RealKai295, melut42 in `README` und `fabric.mod.json` (`contact`/`authors`).
- Kein Weiterverkauf, keine proprietäre Distribution.
- Resource Pack („InfusePack") ist ein separates Werk mit eigener Lizenz → vor Einbindung prüfen; im Zweifel nur als externe URL referenzieren, nicht mitliefern.
- Veröffentlichung auf Modrinth/CurseForge: **optional**, nur nach Freigabe des Auftraggebers.

## 13. Lieferumfang

1. Git-Repository `infuse-fabric` (GPL-3.0, Fork-Historie des Originals).
2. Build-Artefakt `infuse-3.0.0+fabric-26.4.jar`.
3. `DEPLOY.md` (VPS-Einrichtung, Update, Rollback, Backup/Restore).
4. `CONFIG.md` (alle Konfigurations-Keys).
5. Abnahmeprotokoll mit T-01…T-16 und TPS-Messung.
6. Migrationshinweise für Altbestände (`MIGRATION.md`).

## 14. Meilensteine

| M | Inhalt | Ergebnis |
|---|---|---|
| M1 | Projekt-Setup: Loom, Java 25, Fabric API, Mod-Skeleton, Command-/Permission-Gerüst, Config-Loader | Mod startet leer auf 26.4 |
| M2 | Kern-Datenmodell: Effekt-Items (custom_data), PlayerData, Trust, Cooldowns, Persistenz | Items und Daten überleben Restart |
| M3 | Crafting-GUI + Rezepte + Effekt-Drops | Craften funktioniert end-to-end |
| M4 | Rituale + Augmented-Logik + Broadcast/Beacon | Ritual-Ablauf stabil |
| M5 | Alle 14 Effekte + `Apophis`/`Thief` (NMS-frei) | Alle Abilities spielbar |
| M6 | Optionale Hooks: Placeholder API, packetevents, CommandKeys, Webhooks, Resource Pack | Feature-Detection ohne Fehler |
| M7 | Deployment auf VPS, systemd, Backups, Doku | Läuft produktiv |
| M8 | Testdurchlauf, Performance-Messung, Abnahme | DoD erfüllt |

## 15. Risiken

| Risiko | Wirkung | Gegenmaßnahme |
|---|---|---|
| NMS-Klassen (`Emerald`, `Apophis`, `Strength`) nicht 1:1 portierbar | Feature-Verlust | Abstraktion auf Vanilla-APIs, packetevents als Fallback; bei Bedarf Feature-Ersatz mit gleicher Spielwirkung |
| MC 26.4 ist sehr frisch (4 Tage alt) | Mod-Ökosystem instabil | Versionen pinnen, Lockfile, Testserver vor Produktion |
| Kein WorldGuard/BetterTeams-Äquivalent | Weniger Schutz/Integration | Eigene Zonen-Logik + eigenes Trust-System (§7.3/§7.4) |
| GPL-Pflichten | Rechtliche Nacharbeit | Quellcode von Anfang an öffentlich, Attribution im Repo |
| Bukkit-API-Denke im Quellcode (Events, Scheduler) | Fehlerhafte Ports | Konsequente 1:1-Mapping-Tabelle (§5.2), Code-Review je Modul |
| Unbekannte VPS-Ressourcen | TPS-Probleme | Ressourcenprüfung vor M7; `-Xmx`, View-Distance konservativ |

## 16. Offene Punkte (vom Auftraggeber zu liefern, blockieren M7)

1. VPS-Zugang: IP/Hostname, SSH-Benutzer, Betriebssystem, RAM/CPU, freier Port.
2. Bestehende Welt/Plugin-Daten vorhanden? → wenn ja: Dateien bereitstellen (sonst frische Welt).
3. Domain/DNS gewünscht?
4. Discord-Webhook-URL (optional).
5. HTTPS-Host für das Resource Pack (optional).
6. Gewünschte Spielsprache(n) des Servers (Default `en_US`, `de` nicht im Original enthalten).
7. Freigabe zur öffentlichen Veröffentlichung des Quellcodes (GPL-3.0-Pflicht) und ggf. auf Modrinth.
8. Whitelist-Liste bzw. Freigabe, dass Whitelist durch Betreiber gepflegt wird.
