# -*- coding: utf-8 -*-
import sys, re, io
import xml.etree.ElementTree as ET
p = sys.argv[1]
root = ET.parse(p).getroot()
def center(b):
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", b or "")
    if not m: return None
    x1,y1,x2,y2 = map(int, m.groups()); return ((x1+x2)//2, (y1+y2)//2)
i=0
for n in root.iter("node"):
    t = (n.attrib.get("text") or "").strip()
    d = (n.attrib.get("content-desc") or "").strip()
    cl = n.attrib.get("clickable") == "true"
    cls = n.attrib.get("class","")
    if not (t or d or cl): continue
    c = center(n.attrib.get("bounds"))
    if c is None: continue
    print("%2d c=(%4d,%4d) clk=%s %-28s | %s%s" % (i, c[0], c[1], "Y" if cl else "-", cls.split(".")[-1], t, (" {"+d+"}") if d else ""))
    i+=1
