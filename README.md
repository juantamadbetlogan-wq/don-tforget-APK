# Don't Forget (Android 10+)

A small assistant that nudges you before you leave home so you don't forget your wallet, phone, keys, ID, umbrella...

* **Assistant tab** - a "before you go" checklist for today, with a friendly greeting. Tick items off; it tells you when you're all set.
* **My things** - add/edit/delete the items you care about, and pick which days each one applies (e.g. gym bag on Mon/Wed/Fri).
* **Reminders** - set one or more times and days. At that time you get a notification listing what to bring, with **Got everything** and **Snooze 10 min** buttons.
* Reminders survive reboots, app updates, and timezone changes. Everything is stored on the phone; no internet, no account.

minSdk 29 (Android 10), targetSdk 34. Kotlin, only AndroidX + Material libraries.

## Get the APK - option A: no Android Studio (GitHub Actions)
1. Create a new GitHub repo and upload everything in this folder (keep the `.github` folder).
2. Open the repo's **Actions** tab -> **Build APK** -> *Run workflow* (it also runs on every push).
3. When it finishes, open the run and download the **DontForget-APK** artifact (a zip containing `app-debug.apk`).
4. Copy the APK to your phone and install it (allow "install unknown apps" for your file manager/browser).

## Option B: Android Studio
1. File -> Open -> select this folder; let Gradle sync.
2. Build -> Build APK(s). The file lands in `app/build/outputs/apk/debug/app-debug.apk`.
   (Or plug in your phone with USB debugging and press Run.)

## Phone settings that matter
* Allow notifications when asked (Android 13+).
* Android 12+: allow "Alarms & reminders" when prompted so reminders fire on the exact minute.
* Some brands (Xiaomi, Oppo, Vivo, Realme, Huawei, Samsung) kill background apps: set battery to Unrestricted / enable Autostart for this app.
