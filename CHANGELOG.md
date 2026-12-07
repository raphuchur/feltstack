# Changelog

Alle relevanten Änderungen an **FeltStack** werden hier nach Semantic Versioning (SemVer) dokumentiert.

## [1.2.1] - 2026-12-07
- GitHub-Actions-Build behoben: Wechsel auf JDK 21 und direkte Android-SDK-Lizenzannahme ohne das veraltete `tools`-Paket.
- Standard-Repository `raphuchur/feltstack` als Fallback für die In-App-Update-Prüfung hinterlegt.

## [1.2.0] - 2026-12-07
- Integrierte In-App-Update-Prüfung über GitHub Releases mit automatischem APK-Download, Fortschrittsanzeige und direkter Installation.
- Einstellbare Prüf-Frequenz beim App-Start (Standard: einmal pro Tag, optional bei jedem Start, wöchentlich oder nur manuell) sowie Änderungsverlauf in der App.
- GitHub-Vorbereitung mit automatischem Build- und Release-Workflow bei jedem Push sowie nutzerfreundlicher README mit Anleitung und Release-Links.

## [1.1.0] - 2026-12-07
- Erstveröffentlichung von FeltStack im Club-Filz-Design (Dunkelgrün & Warmgold).
- 100 % lokale LAN-Synchronisation (Host-TCP-Server, NSD/mDNS + UDP-Beacon-Discovery, manueller IP/PIN-Beitritt und Auto-Reconnect mit Full-State-Sync).
- Zwei umschaltbare Spielmodi: Poker-Engine (Blinds/Antes, Dealer-Rotation, konfigurierbare Runden, automatische Main-/Side-Pot- & Split-Pot-Berechnung) und Freier Chip- & Pot-Tracker.
- Host-gesteuerter Rebuy-Workflow mit Badge-Benachrichtigung, Snapshot-Undo, manueller Stack-Korrektur und lückenlosem Event-Log.
- Zwei dedizierte Tablet-Modi (Tisch-Board-Übersicht & Single-Tablet Pass-and-Play mit Sitzplatz-Ring und aktivem Bedienfeld) sowie lokale Room-Speicherung für Tisch-Presets und Session-Historie.
