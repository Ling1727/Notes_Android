import xml.etree.ElementTree as ET, sys, io
sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding="utf-8", errors="replace")
for f in [".tmp/qa/e2e/dumps/10_profile_dark.xml", ".tmp/qa/e2e/dumps/04_home_light.xml"]:
    print("==", f)
    root = ET.parse(f).getroot()
    for n in root.iter("node"):
        if n.get("selected") == "true" or n.get("checked") == "true":
            print(" selected/checked:", n.get("resource-id",""), "|", repr(n.get("text",""))[:40], "|", repr(n.get("content-desc",""))[:30], "|", n.get("class","").split(".")[-1], n.get("bounds"))
