import xml.etree.ElementTree as ET, sys, io
sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding="utf-8", errors="replace")
root = ET.parse(".tmp/qa/e2e/dumps/10_profile_dark.xml").getroot()
for n in root.iter("node"):
    t = n.get("text",""); d = n.get("content-desc",""); rid = n.get("resource-id","")
    if t or d or rid:
        print(repr(rid)[:34], "|", repr(t)[:70], "|", repr(d)[:20], "| sel=", n.get("selected"), "| clk=", n.get("clickable"), "|", n.get("bounds"))
