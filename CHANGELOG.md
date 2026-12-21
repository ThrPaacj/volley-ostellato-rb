# Changelog

Tutte le modifiche rilevanti di **Volley Ostellato** sono documentate in questo file.

Il formato segue [Keep a Changelog](https://keepachangelog.com/it/1.1.0/) e il progetto adotta il [Semantic Versioning](https://semver.org/lang/it/).

## [Unreleased]

## [1.0.2] - 2026-12-21

### Modificato
- Aggiornato livello API target e di compilazione ad **Android 16 (`targetSdk 36` / `compileSdk 36`)** per conformità ai requisiti Google Play Store (`versionCode` `10002`).
- Aggiornati Android Gradle Plugin a `8.9.1` e Gradle Wrapper a `8.11.1`.

## [1.0.1] - 2026-12-21

### Modificato
- Incremento versione (`versionName` `1.0.1`, `versionCode` `10001`) per pubblicazione su Google Play Console e aggiornamento pacchetti release APK/AAB.

## [1.0.0] - 2026-12-15

Prima release ufficiale dell'app Android nativa di **ASD Volley Ostellato 2008**.

### Aggiunto
- **5 campionati femminili FIPAV** consultabili in un'unica app, con **Serie C Femminile Gir. C** selezionata di default:
  - Serie C Femminile Gir. C *(predefinita)*
  - Prima Divisione Femminile
  - 17FC Femminile
  - U15F Femminile Gir. C
  - U13F Femminile Gir. C
- **Scheda Campionati**: giornate, risultati, parziali dei set, loghi delle società e evidenziazione automatica delle squadre di Ostellato.
- **Scheda Classifica**: classifica completa aggiornata con punti, partite giocate, vittorie, sconfitte, quozienti e stemmi.
- **Scheda Calendario**: tutte le partite delle squadre Volley Ostellato ordinate per data, con salto automatico alla prossima gara in programma.
- **Probabilità di vittoria e forma**: calcolo pre-partita della probabilità di vittoria e andamento delle ultime 5 gare (`V`/`S` e trend `▲`/`▼`/`▬`).
- **Dettaglio squadra**: tocco sul nome di qualsiasi squadra per consultare tutto il suo calendario stagionale.
- **Navigazione in palestra**: pulsante **Naviga** che apre l'indirizzo del campo di gioco nell'app di mappe senza richiedere permessi di localizzazione.
- **Funzionamento offline-first**: database locale Room pre-popolato (`seed.db`) consultabile anche in modalità aereo.
- **Aggiornamento dati FIPAV**: auto-refresh silenzioso all'apertura (soglia 6 ore per campionato) + pulsante manuale **Aggiorna dati** con cooldown di 15 minuti.

### Design & Esperienza
- Palette ufficiale **Gialloblù** coordinata con [volleyostellato.com](https://volleyostellato.com) (`#061527` / `#0A2540` navy + `#FFD700` oro).
- Font **Poppins** integrato offline e stemma ufficiale del club come icona adattiva dell'app.
- Layout **Edge-to-Edge** per Android 10–15 (`minSdk 29` / `targetSdk 35`).

### Tecnico & Sicurezza
- Ottimizzazione release con **R8** (minificazione codice + resource shrinking) e distribuzione sia **APK firmato** che **Android App Bundle (`.aab`)** per Google Play Store.
- Traffico di rete esclusivamente **HTTPS** (`network_security_config.xml`), nessuna pubblicità, nessun tracciamento, nessun account richiesto ([Informativa Privacy](https://github.com/ThrPaacj/volley-ostellato-rb/blob/master/PRIVACY_POLICY.md)).

[Unreleased]: https://github.com/ThrPaacj/volley-ostellato-rb/compare/v1.0.2...HEAD
[1.0.2]: https://github.com/ThrPaacj/volley-ostellato-rb/compare/v1.0.1...v1.0.2
[1.0.1]: https://github.com/ThrPaacj/volley-ostellato-rb/compare/v1.0.0...v1.0.1
[1.0.0]: https://github.com/ThrPaacj/volley-ostellato-rb/releases/tag/v1.0.0
