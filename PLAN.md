# Auto-Clicker Overlay — Fejlesztési terv (Claude Code)

> Ez a dokumentum a repo gyökerébe kerül. Claude Code ezt olvassa be munkakezdéskor.
> Ha valami ellentmond a kódnak, **a kód nyer** — akkor ezt a fájlt kell frissíteni.

---

## 0. Projekt egy mondatban

Root nélküli Android app, ami egy lebegő overlay panelről vezérelve `AccessibilityService.dispatchGesture()`-rel kattint a képernyő megadott pontjain, pontonként állítható késleltetéssel, profilokba mentve.

---

## 1. Technikai alapvetés

| Tétel | Érték | Indok |
|---|---|---|
| Nyelv | Kotlin 2.0+ | — |
| `minSdk` | 26 | `TYPE_APPLICATION_OVERLAY` innen létezik |
| `compileSdk` / `targetSdk` | 36 | Play követelmény |
| JDK | 17 (Temurin) | AGP 8.x |
| Build | Gradle Kotlin DSL + Version Catalog (`gradle/libs.versions.toml`) | CI-ben determinisztikus |
| Beállító UI | Jetpack Compose | — |
| Overlay UI | **klasszikus View + XML** | ComposeView overlay-ben saját `LifecycleOwner`/`SavedStateRegistryOwner` kell — felesleges kockázat, ne itt kezdjük |
| Perzisztencia | DataStore (Preferences) + `kotlinx.serialization` JSON | Room túllövés 1 táblához |
| DI | nincs / kézi | 4 osztályhoz a Hilt csak CI-időt eszik |
| Aszinkron | Coroutines + `SupervisorJob` | — |

**Package:** `hu.horvath.autoclicker`

---

## 2. Modulstruktúra

Egyetlen `:app` modul. Multi-module csak akkor, ha a build 2 perc fölé megy.

```
app/src/main/java/hu/horvath/autoclicker/
├── MainActivity.kt              # Compose: onboarding + profilszerkesztő
├── ui/
│   ├── PermissionScreen.kt      # overlay + accessibility engedély állapotgép
│   ├── ProfileListScreen.kt
│   └── theme/                   # sötét háttér, teal akcent, monospace a számokhoz
├── service/
│   ├── ClickAccessibilityService.kt   # dispatchGesture wrapper, singleton instance
│   ├── AccessibilityUtils.kt          # ENABLED_ACCESSIBILITY_SERVICES parse (unit tesztelt)
│   └── OverlayService.kt              # foreground service, WindowManager
├── overlay/
│   ├── ControlPanelView.kt      # drag-elhető vezérlősáv (start/stop/+pont/bezárás)
│   ├── PointMarkerView.kt       # számozott kör, drag-gel mozgatható
│   └── PointSettingsView.kt     # pont-paraméter szerkesztő (fókuszálható overlay ablak)
├── engine/
│   ├── ClickEngine.kt           # a ciklus
│   ├── Coords.kt                # normalizált ↔ pixel koordináta átváltás (unit tesztelt)
│   └── ClickPoint.kt            # data class: id, xNorm, yNorm, delayMs, holdMs, enabled
└── data/
    ├── ProfileStore.kt          # DataStore + JSON
    └── Profile.kt
```

---

## 3. Fejlesztési fázisok

Minden fázis **külön PR**, önmagában fordul és fut. Ne kezdj újat, míg az előző nem zöld CI-on.

### 0. fázis — Skeleton + CI
- `gradlew` wrapper commitolva (`gradle-wrapper.jar` is!), `distributionUrl` fix verzió.
- Üres Compose Activity, ami elindul.
- `.github/workflows/ci.yml` fut és zöld.
- **Kész, ha:** PR-ra lefut a build és feltölti a debug APK-t artifactként.

### 1. fázis — Engedély-állapotgép
- `Settings.canDrawOverlays(context)` — ha false, `ACTION_MANAGE_OVERLAY_PERMISSION` intent.
- Accessibility service állapot: `Settings.Secure.getString(cr, ENABLED_ACCESSIBILITY_SERVICES)` parse-olás a saját komponensnévre.
  - Nincs rá hivatalos API. Írj rá helper függvényt (`AccessibilityUtils.isServiceEnabled`) **unit teszttel** a string-parse-ra (üres string, trailing `:`, más csomag prefix-e a miénkkel).
- UI: két kártya, mindkettő „Engedélyezés" gombbal, `onResume`-ban újraellenőrzés.
- **Kész, ha:** mindkét engedély megadása után megjelenik a „Start" gomb.

### 2. fázis — AccessibilityService
- `res/xml/accessibility_config.xml`:
  ```xml
  <accessibility-service
      android:canPerformGestures="true"
      android:accessibilityEventTypes="typeAllMask"
      android:accessibilityFeedbackType="feedbackGeneric"
      android:notificationTimeout="100" />
  ```
- Manifestben `android:permission="android.permission.BIND_ACCESSIBILITY_SERVICE"` + `android:exported="true"`.
- Statikus `instance: ClickAccessibilityService?` a `onServiceConnected`/`onDestroy`-ban állítva. (Kényelmetlen, de az `AccessibilityService`-hez nem lehet bind-olni. Ne próbálj Binder-t.)
- `click(x, y, holdMs)` → `GestureDescription` egyszálú `Path`-szel.
- **Kész, ha:** MainActivity-ből egy teszt-gomb kattint a képernyő közepére.

### 3. fázis — Overlay
- `OverlayService : Service`, `startForeground()` **azonnal** az `onStartCommand` elején (5 mp-en belül kötelező, különben ANR-crash).
  - Notification channel: `IMPORTANCE_LOW`, „Auto-clicker fut", Stop action-nel.
  - `foregroundServiceType="specialUse"` + `<property>` indoklás a manifestben (API 34+ követelmény).
- `WindowManager.LayoutParams`:
  ```
  TYPE_APPLICATION_OVERLAY,
  FLAG_NOT_FOCUSABLE or FLAG_LAYOUT_NO_LIMITS,
  PixelFormat.TRANSLUCENT
  ```
- Vezérlősáv drag: `OnTouchListener`, `ACTION_MOVE`-ban `params.x/y` update + `updateViewLayout`. Tapasztalati küszöb: 8dp elmozdulás alatt kattintásnak számít, felette drag.
- **Kész, ha:** a panel megjelenik más appok fölött, mozgatható, és a Stop leállítja a service-t.

### 4. fázis — Pontkezelés
- „+" gomb → új `PointMarkerView` a képernyő közepére, számozva.
- Marker drag-gel mozgatható, koppintásra kis popup: delay (ms) és hold (ms) mező, törlés.
- **KRITIKUS:** futás indításakor minden overlay view flagje váltson `FLAG_NOT_TOUCHABLE`-re, különben a saját markereden landol a gesture. Leállításkor vissza.
  - A vezérlősáv marad touchable, de húzd a képernyő szélére és tedd félig áttetszővé.
- **Kész, ha:** 3 pont felvehető, mozgatható, paraméterezhető.

### 5. fázis — ClickEngine
- Coroutine-alapú ciklus (`ClickEngine`), `MutableStateFlow`-val jelzett futásállapot.
- Drift-kompenzáció: ha a mért ciklusidő tartósan >20%-kal hosszabb a névlegesnél, logolj warningot. Ne próbálj busy-wait-elni.
- Opcionális: ismétlésszám-limit és „stop N perc után".
- **Kész, ha:** stabilan ketyeg 10+ percig, a Stop azonnal hat.

### 6. fázis — Profilok
- Mentés/betöltés/átnevezés, JSON a DataStore-ban.
- Séma-verzió mező a `Profile`-ban (`schemaVersion: Int = 1`) — később megspórol egy migrációs fejfájást.
- **Kész, ha:** app-újraindítás után visszatöltődik az utolsó profil.

### 7. fázis — Csiszolás
- Képernyőforgatás: a pontok normalizált (0..1) koordinátán tárolódnak, ne pixelben — különben forgatás után szétesik.
- Kilépéskor takarítás: `removeView` minden overlay-re, különben `WindowLeaked`.
- README screenshotokkal.

---

## 4. GitHub Actions

Lásd `.github/workflows/ci.yml` és `release.yml` — a workflow-fájlok a mérvadóak.

**Megjegyzések:**
- Az Android SDK **elő van telepítve** az `ubuntu-latest` runneren — ne installáld újra, 3 percet vesz el.
- `cache-read-only` PR-eken: a cache-t csak a `main` írja, így nem hizlalják szét a feature branch-ek.
- A `wrapper-validation` nem opcionális: ez véd a csereberélt `gradle-wrapper.jar` ellen.
- Az emulátoros instrumentation job **lassú (~8-12 perc)** és flaky — csak akkor vegyük fel, ha lesz mit futtatni rajta (DataStore mentés/betöltés, koordináta-normalizálás). Az AccessibilityService-t CI-emulátoron nem lehet értelmesen engedélyezni és tesztelni. A gesture-logikát manuálisan kell tesztelni eszközön.

### Beállítandó GitHub Secrets (release-hez)

| Név | Előállítás |
|---|---|
| `KEYSTORE_BASE64` | `base64 -w0 release.jks` (macOS: `base64 -i release.jks`) |
| `KEYSTORE_PASSWORD` | |
| `KEY_ALIAS` | |
| `KEY_PASSWORD` | |

> A keystore-t **soha** ne commitold. `.gitignore`: `*.jks`, `*.keystore`, `local.properties`.

---

## 5. Munkamódszer (Claude Code-nak)

1. **Egy fázis = egy branch = egy PR.** Branch név: `feat/03-overlay`, `fix/marker-touch-flag`.
2. Commit előtt mindig: `./gradlew ktlintFormat && ./gradlew testDebugUnitTest assembleDebug`.
3. Ha a CI piros: **először a report artifactot nézd meg**, ne találgass a log alapján.
4. A `PLAN.md`-t frissítsd, ha a valóság eltért a tervtől — a fázis PR-jában, ugyanabban a commitban.
5. Minden fázis végén rövid manuális teszt-checklist a PR leírásába (mit próbáltam ki eszközön).

### Amit ne csinálj

- Ne vezess be Hilt-et / multi-module-t / KMP-t, amíg nincs rá konkrét fájdalom.
- Ne írj emulátoros tesztet az accessibility gesture-re. Nem fog menni.
- Ne próbáld programból engedélyezni az accessibility service-t. Nincs rá út root nélkül, és a próbálkozás gyanús kódot hagy a repóban.
- Ne használj `Thread.sleep`-et a click loopban.
- Ne commitolj `local.properties`-t.

---

## 6. Ismert korlátok (dokumentáld a README-ben)

- `FLAG_SECURE` ablakokba (bank, DRM) a gesture nem jut be.
- Sok játék anti-cheatje kiszűri az injektált eseményeket (`isFromSource` / `FLAG_SYNTHETIC`).
- A `delay()` pontossága kb. ±10–15 ms; doze/battery optimalizáció alatt romolhat. Ha ennél pontosabb kell → Shizuku + `input tap`, de az külön projekt.
- Play Store-ra publikálva az accessibility API használatát külön indokolni kell. Ez az app reálisan **sideload / F-Droid** terjesztésű.
- Gyártói agresszív háttérkorlátozás (Xiaomi, Huawei, Samsung) leölheti a foreground service-t — a README-ben irányítsd a felhasználót az „Autostart / korlátlan akku" beállításra.

---

## 7. Definition of Done (teljes projekt)

- [ ] Friss telepítés után az onboarding végigvezet mindkét engedélyen.
- [ ] 5 pont felvehető, egyenként paraméterezhető, sorrendben kattint.
- [ ] 30 perc folyamatos futás crash és leak nélkül (`adb shell dumpsys window | grep -c AppWindowToken` nem nő).
- [ ] Forgatás után a pontok a helyükön maradnak.
- [ ] Profil túléli az app-újraindítást.
- [ ] `main` zöld, tag-re aláírt APK jelenik meg a Releases alatt.

---

## 8. Eltérések a tervtől (aktuális állapot)

A repo üresen indult, ezért a 0–7. fázis **egyetlen kezdő branchen** készült el
(`claude/autoclicker-overlay-plan-ys1h87`) — a további munka már fázisonként
külön PR-ban megy.

Kódbeli eltérések az eredeti tervhez képest:

- **`ClickEngine.start()` nem a `ClickAccessibilityService`-t kapja**, hanem egy
  `suspend (ClickPoint) -> Unit` lambdát. Így az engine Android-függőség nélkül
  unit tesztelhető (`ClickEngineTest` virtuális idővel fut). A lambdát az
  `OverlayService` köti be a service `click()`-jére.
- **A pontok kezdettől normalizált (0..1) koordinátán tárolódnak** (`xNorm`,
  `yNorm`) — a 7. fázis forgatás-követelménye miatt nem volt értelme előbb
  pixelben tárolni, aztán migrálni. Az átváltás a `Coords` objektumban van,
  unit tesztelve.
- **`PointSettingsView`**: a marker-koppintásra nyíló szerkesztő nem popup,
  hanem külön, fókuszálható overlay ablak (a `FLAG_NOT_FOCUSABLE` nélkül tud
  csak billentyűzetet fogadni az `EditText`).
- **Az overlay ablakok flagjei közt `FLAG_LAYOUT_IN_SCREEN` is van**, hogy a
  marker-pozíciók és a gesture-koordináták ugyanabban a koordinátarendszerben
  legyenek.
- **Törléskor a pontok újraszámozódnak** (nem marad lyuk a sorszámokban).
- A JetBrains Mono helyett rendszer-monospace fontot használunk — külön font
  asset nélkül.
- **Folyamatos nyomva tartás pontonként** (`ClickPoint.continuousHold`): az
  így megjelölt pont a futás elején lenyomódik és a leállításig nyomva marad,
  a többi pont közben ciklikusan kattint. Mivel egy új `dispatchGesture`
  megszakítaná a folyamatban lévő gesztust, a tartás láncolt
  `continueStroke` szegmensekkel megy (250 ms-onként), és a kattintások a
  tartott ujjakkal **közös** `GestureDescription`-be fésülve kerülnek
  kiküldésre (`ClickAccessibilityService.dispatchWithHolds`). Megszakadó
  gesztus (pl. a felhasználó képernyőt érint) után a lánc újraindul — az ujj
  egy pillanatra felemelkedik. Az engine `Clicker` interfészt kap
  (`tap`/`startHold`/`stopHold`), unit tesztekkel.
  A leállítás többszörösen bebiztosított: minden gesture-várakozás időkorlátos
  (elmaradó rendszer-callback nem ragaszthatja be a mutexet), a `stopHold`
  előbb megszakítja a keep-alive ciklust, sikertelen láncolt felengedésnél
  friss nem-folytatódó tapot küld tartalékként, és az `OverlayService` a motor
  leállásakor védőhálóként `releaseAllHolds()`-ot hív.
- **Megosztott debug keystore a repóban** (`app/debug.keystore`, standard
  `androiddebugkey`/`android` credentialökkel): minden debug build — lokális
  és CI — ugyanazzal a kulccsal van aláírva, így a CI artifact APK mindig
  frissíthető a korábban telepített fölé. A `.gitignore` `*.keystore` szabálya
  alól ez kivétel. Release keystore (`release.jks`) hiányában a release build
  is erre esik vissza. Ez a kulcs szándékosan publikus — éles terjesztéshez
  továbbra is a Secrets-ből jövő `release.jks` való.
