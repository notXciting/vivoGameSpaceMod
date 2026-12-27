import os
mp = r"C:\Coding\Game Center\extraction\decoded\AndroidManifest.xml"
s = open(mp, encoding="utf-8", errors="ignore").read()
if "TwoThumbService" not in s:
    svc = """        <service android:name="com.gamespace.helper.TwoThumbService" android:exported="false" android:foregroundServiceType="specialUse">
            <property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" android:value="two thumb launch overlay"/>
        </service>
    """
    k = s.rfind("</application>")
    s = s[:k] + svc + s[k:]
    open(mp, "w", encoding="utf-8").write(s)
    print("service added")
else:
    print("service already present")
