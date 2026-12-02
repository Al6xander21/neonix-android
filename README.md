<h1 align="center">Neonix per Android</h1>

<p align="center">
  Il browser gaming Neonix sul telefono: tema scuro neon, schede, Nuova scheda personalizzabile e
  <b>blocco pubblicità integrato</b> (uBlock Origin), anche su YouTube.
</p>

<p align="center">
  <a href="https://github.com/Al6xander21/neonix-android/releases/latest">
    <img src="https://img.shields.io/badge/Scarica%20Neonix-Android%2010%2B-00f0ff?style=for-the-badge&logo=android&logoColor=white" alt="Scarica Neonix per Android">
  </a>
</p>

## Installazione

1. Apri la pagina **Releases** dal telefono e scarica `Neonix-<versione>.apk`.
2. Aprilo: Android chiede di consentire l'installazione di app dal browser o dal file manager che stai usando. Consentila.
3. Installa e apri Neonix.

Gli aggiornamenti successivi arrivano da soli: nel menu ⋮ compare **Aggiorna Neonix**.

Richiede Android 10 o successivo, su telefoni a 64 bit (praticamente tutti quelli degli ultimi anni).

## Funzioni

- **Motore Firefox (GeckoView)**: siti veloci e compatibili, video protetti (DRM) inclusi.
- **Scudo**: uBlock Origin integrato blocca pubblicità, popup e tracker. Tocca lo scudo per vedere quanti elementi ha bloccato e per disattivarlo su un singolo sito.
- **Schede** con anteprime, apertura dei link in nuova scheda o in background, riapertura dell'ultima scheda chiusa.
- **Nuova scheda** con icone vere dei siti, scorciatoie modificabili (tieni premuto), siti più visitati, sfondo e colori personalizzabili.
- **Preferiti, cronologia, download** (nella cartella Download del telefono), trova nella pagina, versione desktop dei siti, condivisione.
- **Colori neon**: Cyber, Toxic, Inferno, Ultraviolet, Ice.

## Per sviluppatori

Serve Windows con JDK 21. Gli script in `scripts/` preparano tutto:

```powershell
.\scripts\setup-sdk.ps1            # Android SDK (cmdline-tools)
.\scripts\fetch-ublock.ps1         # uBlock Origin per l'app
.\scripts\setup-build.ps1          # Gradle, local.properties, chiave di firma
.\scripts\build.ps1                # APK firmato in release\
```

La chiave di firma (`keystore/`) resta sul PC e non va mai pubblicata: serve per tutti gli aggiornamenti futuri.
