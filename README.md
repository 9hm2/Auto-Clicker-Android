# Auto Clicker (Android)

Root nélküli auto-clicker Android-ra: egy lebegő overlay panelről vezérelve
`AccessibilityService.dispatchGesture()`-rel kattint a képernyő megadott
pontjain, pontonként állítható késleltetéssel és nyomva tartással, profilokba
mentve.

## Letöltés

A legfrissebb `main`-build APK-ja mindig a
[**latest** release](https://github.com/9hm2/Auto-Clicker-Android/releases/tag/latest)
alól tölthető le — a CI minden `main`-re menő push után automatikusan frissíti.
Verziózott kiadások: `v*` tag pusholásával készülnek (lásd
`.github/workflows/release.yml`).

## Használat

1. Telepítés után az app végigvezet két engedélyen:
   - **Megjelenítés más appok fölött** — a lebegő panelhez,
   - **Kisegítő lehetőségek szolgáltatás** — a kattintások végrehajtásához.
2. A **Start** gomb elindítja az overlay-t: megjelenik a vezérlősáv
   (indítás/leállítás, új pont, bezárás), amit drag-gel bárhová húzhatsz.
3. A **＋** gombbal veszel fel pontokat. A számozott markerek drag-gel
   mozgathatók; koppintásra beállítópanel nyílik (késleltetés ms, nyomva
   tartás ms, engedélyezés, törlés).
   - A **Folyamatos nyomva tartás** kapcsolóval a pont nem kattint, hanem a
     futás teljes ideje alatt lenyomva marad (pl. játékbeli futás-gomb). Az
     ilyen pontot a markerén ∞ jelöli, és a többi pont közben normálisan
     kattint.
4. A ▶ gomb indítja a ciklust: a pontok sorrendben, a beállított
   késleltetésekkel kattintanak, amíg le nem állítod (■ gomb vagy a
   notification **Leállítás** gombja).
5. A pontok automatikusan az aktív profilba mentődnek; a főképernyőn
   profilt válthatsz, átnevezhetsz, törölhetsz.

A pontok normalizált koordinátán tárolódnak, így képernyőforgatás után is a
helyükön maradnak.

## Build

```bash
./gradlew assembleDebug
```

Követelmények: JDK 17+, Android SDK (compileSdk 36).

### Aláírás

A repóban commitolt, megosztott debug keystore van (`app/debug.keystore`,
jelszó: `android`), így **minden build — lokális és CI — ugyanazzal a kulccsal
írja alá az APK-t**, és a CI-ból letöltött APK mindig telepíthető a korábbi
fölé. Ez a kulcs szándékosan nem titok; éles terjesztéshez ne ezt használd.

Ha valódi release kulcsot állítasz be (GitHub Secrets, lásd `PLAN.md` és
`.github/workflows/release.yml`), a tag-re készülő release APK azzal készül;
secrets nélkül a release build is a debug kulcsra esik vissza.

## Ismert korlátok

- `FLAG_SECURE` ablakokba (bank, DRM) a gesture nem jut be.
- Sok játék anti-cheatje kiszűri az injektált (szintetikus) eseményeket.
- A `delay()` pontossága kb. ±10–15 ms; doze/battery optimalizáció alatt
  romolhat. Ha ennél pontosabb kell, az Shizuku + `input tap` terület — külön
  projekt.
- Az accessibility API használata miatt az app reálisan **sideload / F-Droid**
  terjesztésű; Play Store-hoz külön indoklás kellene.
- Agresszív gyártói háttérkorlátozás (Xiaomi, Huawei, Samsung) leölheti a
  foreground service-t — engedélyezd az apphoz az „Autostart" / „Nincs
  akkumulátor-korlátozás" beállítást.

## Fejlesztés

A fejlesztési terv és a fázisok: [PLAN.md](PLAN.md). CI: GitHub Actions
(`ktlint`, `detekt`, Android lint, unit tesztek, debug APK artifact).
