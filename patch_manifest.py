import os
import xml.etree.ElementTree as ET

MANIFEST = "android/app/src/main/AndroidManifest.xml"
NS = "http://schemas.android.com/apk/res/android"
ET.register_namespace("android", NS)

if not os.path.exists(MANIFEST):
    raise FileNotFoundError(MANIFEST)

tree = ET.parse(MANIFEST)
root = tree.getroot()

perms = [
    "android.permission.INTERNET",
    "android.permission.FOREGROUND_SERVICE",
    "android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK",
    "android.permission.POST_NOTIFICATIONS",
    "android.permission.WAKE_LOCK",
    "android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS",
    "android.permission.SCHEDULE_EXACT_ALARM",
    "android.permission.RECEIVE_BOOT_COMPLETED",
    "android.permission.VIBRATE",
]
have = {e.attrib.get("{%s}name" % NS) for e in root.findall("uses-permission")}
for p in perms:
    if p not in have:
        el = ET.Element("uses-permission")
        el.set("{%s}name" % NS, p)
        root.insert(0, el)

app = root.find("application")
if app is None:
    raise RuntimeError("application etiketi bulunamadi")
names = {e.attrib.get("{%s}name" % NS) for e in app.findall("service")}
if ".HafizPlayerService" not in names:
    svc = ET.Element("service")
    svc.set("{%s}name" % NS, ".HafizPlayerService")
    svc.set("{%s}exported" % NS, "false")
    svc.set("{%s}foregroundServiceType" % NS, "mediaPlayback")
    app.append(svc)

tree.write(MANIFEST, encoding="utf-8", xml_declaration=True)
print("AndroidManifest.xml guncellendi.")
