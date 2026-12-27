import xml.etree.ElementTree as ET, sys, io
sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding="utf-8", errors="replace")
for f in [".tmp/ui-cleared.xml", ".tmp/ui-typed.xml"]:
    print("=====", f)
    try:
        root = ET.parse(f).getroot()
    except Exception as e:
        print("ERR", e); continue
    for n in root.iter("node"):
        rid = n.get("resource-id",""); t = n.get("text",""); d = n.get("content-desc","")
        if rid or t or d:
            print(repr(rid)[:46], "| text=", repr(t)[:70], "| desc=", repr(d)[:30], "| cls=", n.get("class","").split(".")[-1], "| clk=", n.get("clickable"), "| en=", n.get("enabled"), "| bounds=", n.get("bounds"))
