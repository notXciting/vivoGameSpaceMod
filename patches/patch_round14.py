import os

base = r"C:\Coding\Game Center\extraction\decoded\res"

NOTE = ('<TextView android:textSize="11.0sp" android:textColor="#FF6FB8FF" android:gravity="center" '
        'android:id="@+id/gs_gesture_note" android:layout_width="0.0dp" android:layout_height="wrap_content" '
        'android:layout_marginTop="2.0dp" android:layout_marginBottom="10.0dp" '
        'android:text="Needs floating window &amp; autostart permissions, plus background power usage allowed - tap to enable" '
        'android:includeFontPadding="false" android:clickable="true" android:focusable="true" '
        'app:layout_constraintTop_toBottomOf="@id/gesture_bg2" app:layout_constraintBottom_toBottomOf="parent" '
        'app:layout_constraintStart_toStartOf="parent" app:layout_constraintEnd_toEndOf="parent" />')

for rel in [r"layout\gs_home_setting_startup.xml", r"layout-v22\gs_home_setting_startup.xml"]:
    p = os.path.join(base, rel)
    s = open(p, encoding="utf-8").read()
    if "gs_gesture_note" in s:
        print("already", rel)
        continue
    # 1) drop the bottom constraint on gesture_bg2 so the note can sit underneath it
    old_bg = ('<ImageView android:id="@id/gesture_bg2" android:layout_width="240.0dp" android:layout_height="98.0dp" '
              'android:src="@drawable/gs_setting_startup_pressure_bg3" '
              'app:layout_constraintBottom_toBottomOf="parent" ')
    if old_bg not in s:
        print("FAIL bg2 pattern", rel)
        continue
    s = s.replace(old_bg, old_bg.replace(' app:layout_constraintBottom_toBottomOf="parent"', ''), 1)
    # 2) append the note right after gesture_bg2
    marker = 'android:src="@drawable/gs_setting_startup_pressure_bg3" app:layout_constraintEnd_toEndOf="parent" '
    i = s.find('android:id="@id/gesture_bg2"')
    j = s.find('/>', i)
    if i < 0 or j < 0:
        print("FAIL bg2 tag", rel)
        continue
    insert_at = j + 2
    s = s[:insert_at] + "\n        " + NOTE + s[insert_at:]
    open(p, "w", encoding="utf-8").write(s)
    print("OK", rel)
print("done")
