# MOEIS Sync

Android app that fills in MOEIS Murid daily class attendance (Kehadiran Harian) from eDatang check-ins.

1. Log in to idMe once inside the app (IC number and password are saved encrypted on the phone).
2. Pick the class and date (DD/MM/YYYY, calendar picker), tap **Import attendance**.
3. Students who didn't check in on eDatang are set to *Tidak Hadir*; pick Kategori and Sebab
   (PONTENG and MASALAH KELUARGA first). Switch anyone back to *Hadir* if eDatang was wrong.
4. **Simpan** or **Simpan & Sahkan** uploads to MOEIS, then the app re-reads MOEIS to check it saved.
   Optional: opens the MOEIS page and takes a screenshot.

Two-way: if MOEIS already has data for that day, the app shows the MOEIS version and flags where eDatang
disagrees. Name differences between MOEIS and eDatang are listed so you can link or ignore them.

Failed steps raise a notification; crashes and errors are saved under Settings → Crash reports.

APK: GitHub Actions → latest "Build APK" run → artifact `moeissync-debug-apk`.

The signing keystore in `app/` is a throwaway key used only so updates install over each other.
