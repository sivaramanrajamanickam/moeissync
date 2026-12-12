# MOEIS Sync test checklist (Oppo A71k, Android 13)

Use a school day that is NOT yet disahkan for the first real upload, or a class you can fix by hand.

## Login
- [ ] First open asks for IC + password; "Save & log in" opens idMe and fills the IC, then the password.
- [ ] After login the screen returns home and shows "Logged in to MOEIS"; the Kelas list shows your class.
- [ ] Settings → Change login works; Forget removes it and logs out.
- [ ] Wrong password: auto login stops after 3 tries and a notification appears.

## Import
- [ ] Pick class + date with the calendar (date shows DD/MM/YYYY and day name). Arrows move one day.
- [ ] Import on 11/11/2026 for 3 Merah: 20 students, 1 Tidak Hadir (matches MOEIS), banner says MOEIS already saved.
- [ ] A weekend/holiday shows "eDatang has no check-ins".
- [ ] Name differences card appears if a name doesn't match; Link and Ignore work and are remembered.

## Edit
- [ ] Hadir / Tidak Hadir switch works; Tidak Hadir shows quick chips + Kategori + Sebab.
- [ ] Sebab list changes with Kategori. Missing reasons are outlined red when uploading.
- [ ] "Use MOEIS" / "Use eDatang" switches the version on an already-saved day.

## Upload
- [ ] Simpan: confirm dialog lists absentees; success banner + notification; re-import shows same data.
- [ ] Simpan & Sahkan: MOEIS page opens, screenshot appears after ~4 s, "Save to gallery" puts it in Pictures/MOEIS Sync.
- [ ] Editing an already disahkan day: note whether MOEIS accepts the change or refuses (report back).
- [ ] Turn off mobile data during upload: notification "Simpan failed" appears.

## Crash report
- [ ] Settings → Test crash closes the app; reopening shows the crash dialog; report can be copied/shared.
