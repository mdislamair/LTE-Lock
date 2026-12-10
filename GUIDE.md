# LTE Lock: build and install guide (Redmi 8, SIM 2 Jio)

## What it does

- No Shizuku, no root, no PC cable needed on the phone.
- Android does not let normal apps change the network mode directly. So this app does what you do by hand: it opens the hidden **Phone information** screen, picks **SIM 2 (Phone 1)**, picks **LTE only**, and closes the screen again.
- It runs:
  - about 25 seconds after the phone starts (once you have unlocked it),
  - every 3 hours,
  - right after you switch the tile **On**.
- If the phone is locked or the screen is off at that moment, it waits and runs after you unlock.
- The only control is the **LTE Lock** tile in Quick Settings (tap = On/Off). On Android 10+ the tile's small text shows the last result, for example `OK 14:32`.
- It uses almost no battery: nothing runs in the background except one alarm every 3 hours.

---

## Part 1: Build the APK (free, using GitHub)

You need a computer (or a phone browser in "Desktop site" mode) for the upload.

1. Sign in at github.com and click **New repository**. Name it `LteLock`. Make it **Private**. Click **Create repository**.
2. Unzip `LteLock.zip` on your computer. Keep the folder structure exactly as it is. The hidden folder `.github` must be included.
3. On the new repository page click **uploading an existing file**. Drag the **contents** of the unzipped folder in (`app`, `.github`, `build.gradle`, and so on). Click **Commit changes**.
4. Open the **Actions** tab. If asked, click **I understand my workflows, enable them**.
5. Click **Build APK** on the left, then **Run workflow**, then the green **Run workflow** button.
6. Wait 3 to 6 minutes until the run shows a green tick.
7. Open the finished run. Under **Artifacts** download **LteLock-apk**. Unzip it. Inside is `app-debug.apk`.
8. Send `app-debug.apk` to the Redmi 8 (Telegram, Drive, USB, or download it directly on the phone).

If step 6 shows a red cross, open the run, copy the red error text, and send it to me. I will fix it.

**Alternative with Android Studio:** open the folder, wait for Gradle sync, then **Build > Build Bundle(s) / APK(s) > Build APK(s)**.

---

## Part 2: Install on the Redmi 8

1. Open `app-debug.apk` on the phone. If asked, allow **Install unknown apps** for the app you opened it from. Tap **Install**. If MIUI shows a security scan, tap **Install anyway**.
2. The app icon is called **LTE Lock**. Tap it once. It shows no screen. It just takes you to **Accessibility settings**.
3. Find **LTE Lock** (under *Downloaded apps* or *Installed services*), turn it **On**, and tap **Allow / OK**.

---

## Part 3: MIUI settings (important on Xiaomi)

Open **Settings > Apps > Manage apps > LTE Lock** and set:

- **Autostart**: On
- **Battery saver**: **No restrictions**
- **Other permissions**:
  - **Display pop-up windows while running in the background**: **Allow** (MIUI blocks the phone-info screen from opening without this)
  - **Start in background** (if you see it): Allow

---

## Part 4: Add the tile

1. Swipe down twice to open Quick Settings.
2. Tap the pencil (edit).
3. Drag **LTE Lock** into the active tiles.
4. Tap it to turn On or Off.

---

## Part 5: Test

1. Make sure the tile is **Off**, then tap it to turn it **On**.
2. After about 2 seconds you should see the phone-info screen open for a few seconds and then close by itself.
3. The tile's small text should say `OK hh:mm`.
4. Restart the phone, unlock it, and wait about 30 seconds. The same thing should happen.

---

## If something fails

The tile's small text shows a short code:

| Tile text | Meaning | Fix |
|---|---|---|
| `Enable accessibility` | Service is not on | Redo Part 2, step 3 |
| `Failed: no screen` | Phone-info screen could not be opened | Check the pop-up permission in Part 3. If still failing, tell me how you open the screen by hand (a dial code or a menu path) |
| `Failed: sim` | Could not pick SIM 2 | The selector text differs. Edit `SIM_TEXT` in `Config.java` (for example `SIM 2`) or set it to `""` |
| `Failed: net label` / `net spinner` / `net option` | The words on screen differ | Edit `LABEL` and `TARGET` in `Config.java` to match your screen exactly |
| `Failed: verify` | It clicked but the value did not change | Tell me, I will adjust |
| `OK hh:mm (already)` | It was already on LTE only | Nothing to do |

After any edit to `Config.java`, commit it on GitHub and run **Build APK** again, then reinstall the new APK over the old one.

## Notes

- Everything specific to your phone is in `app/src/main/java/app/ltelock/Config.java`.
- The app only reads the window of the phone-info app, never your other apps. It has no internet permission.
- To remove it: turn the tile Off, turn off the Accessibility service, then uninstall.
