import re

base = r"C:\Coding\Game Center\extraction\decoded"
new_tv = ('    <TextView android:textSize="12.0sp" android:textColor="#FFFF3B30" android:gravity="center" '
          'android:id="@+id/gs_modded_by" android:layout_width="wrap_content" android:layout_height="wrap_content" '
          'android:layout_marginTop="16.0dp" android:text="Modded by Jee" android:includeFontPadding="false" '
          'app:layout_constraintTop_toBottomOf="@id/cl_cube" app:layout_constraintEnd_toEndOf="parent" '
          'app:layout_constraintStart_toStartOf="parent" />')

pat = re.compile(r'\s*<TextView[^>]*android:id="@\+id/gs_modded_by"[^>]*/>', re.S)

for sub in [r"\res\layout\gs_home_setting_cube.xml", r"\res\layout-v22\gs_home_setting_cube.xml"]:
    p = base + sub
    s = open(p, encoding="utf-8", errors="ignore").read()
    if pat.search(s):
        s = pat.sub("\n" + new_tv, s, count=1)
        open(p, "w", encoding="utf-8").write(s)
        print("updated", sub)
    else:
        print("not found", sub)
