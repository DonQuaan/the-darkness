#!/usr/bin/env python3
"""Tìm chỗ người chơi tự đi vào rồi không tự ra được trong mẫu máy farm (khối của máy không đập được nên kẹt là kẹt hẳn).
    python tools/litematic/kiem_hoc.py [ten ...]     # mã thoát 1 nếu có hố kẹt
Xấp xỉ: bước lên 1 khối, rơi tự do, leo thang và nước. Ô ngoài mẫu coi là đất nếu nằm dưới mặt đất của máy (NGAM), còn lại là không khí."""
import collections, json, sys
from pathlib import Path

DAY = Path(__file__).resolve().parent
sys.path.insert(0, str(DAY))
from build import doc_nbt
NGAM = {"slime": 96}
RONG=("air","torch","lever","button","sign","carpet","redstone_wire","tripwire","rail","sapling","propagule","mushroom","fungus","flower","short_grass","tall_grass","fern","light","water","ladder","vine","bubble_column","string","moss_carpet","azalea_","banner","pressure_plate","repeater","comparator","scaffolding","bamboo_sapling","lava","snow","cave_air","structure_void")
def chay(ten):
    d=doc_nbt(DAY/"ra"/f"{ten}.nbt"); tt=json.loads((DAY.parent.parent/"mod/may/res/data/dqmay/may"/f"{ten}.json").read_text(encoding="utf8"))
    pal=[]
    for p in d["palette"]:
        n=p["id"].replace("minecraft:",""); q=p.get("properties",{})
        pal.append((n,q))
    B={tuple(b["pos"]):pal[b["state"]] for b in d["blocks"]}
    sx,sy,sz=d["size"]
    def k(p): return B.get(p,("stone" if p[1]<NGAM.get(ten,0) else "air",{}))
    def rong(p):
        n,q=k(p)
        if n.endswith("slab"): return q.get("type")=="bottom"
        if n.endswith("trapdoor") : return q.get("open")=="true"
        if n.endswith("door"): return True
        if n.endswith("mushroom_block"): return False
        return any(n==r or n.endswith("_"+r) or n.endswith(r) for r in RONG) and "sea_lantern"!=n and "redstone_lamp"!=n
    def slab(p): n,q=k(p); return n.endswith("slab") and q.get("type")=="bottom"
    def leo(p): n,_=k(p); return n in("ladder","vine","scaffolding","water","bubble_column")
    def lava(p): return k(p)[0]=="lava"
    def do(p): x,y,z=p; return slab(p) or k(p)[0].endswith("carpet") or not rong((x,y-1,z)) and y>0 or leo(p) or y==0
    def dung(p): x,y,z=p; return rong(p) and rong((x,y+1,z)) and 0<=x<sx and 0<=z<sz and 0<=y<=sy
    def ke(p):
        x,y,z=p; r=[]
        if leo(p):
            for q in((x,y+1,z),(x,y-1,z)):
                if dung(q): r.append(q)
        for dx,dz in((1,0),(-1,0),(0,1),(0,-1)):
            q=(x+dx,y,z+dz)
            if not(0<=q[0]<sx and 0<=q[2]<sz): r.append("ngoai"); continue
            if dung(q): r.append(q)
            u=(x+dx,y+1,z+dz)
            if rong((x,y+2,z)) and dung(u): r.append(u)
        o=[]
        for q in r:
            if q=="ngoai": o.append(q); continue
            while not do(q): q=(q[0],q[1]-1,q[2])
            o.append(q)
        return o
    c=tuple(tt["cho"])
    while not do(c): c=(c[0],c[1]-1,c[2])
    den={c}; h=collections.deque([c]); nguoc=collections.defaultdict(set)
    while h:
        p=h.popleft()
        if p=="ngoai": continue
        for q in ke(p):
            nguoc[q].add(p)
            if q not in den: den.add(q); h.append(q)
    ve={c}; h=collections.deque([c])
    if "ngoai" in den: ve.add("ngoai"); h.append("ngoai")
    while h:
        for p in nguoc[h.popleft()]:
            if p not in ve: ve.add(p); h.append(p)
    ket=[p for p in den if p not in ve and p!="ngoai" and not lava(p)]
    # gom cụm
    s=set(ket); cum=[]
    while s:
        g=[s.pop()]; i=0
        while i<len(g):
            x,y,z=g[i]; i+=1
            for a in(-1,0,1):
                for b in(-1,0,1):
                    for e in(-1,0,1):
                        q=(x+a,y+b,z+e)
                        if q in s: s.remove(q); g.append(q)
        cum.append(sorted(g))
    print(ten,"cho",c,"di toi",len(den),"ra ngoai","ngoai" in den,"| cum ket",len(cum))
    for g in sorted(cum,key=len)[:40]:
        x,y,z=g[0]; vao={q for p in g for q in nguoc[p] if q in ve}
        print("   ",len(g),"o",g[0],k(g[0])[0],"duoi",k((x,y-1,z))[0],"vao tu",sorted(vao,key=str)[:2])
    return len(cum)
if __name__=="__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    sys.exit(1 if sum(chay(t) for t in sys.argv[1:] or ["ngoc","sach","cat","da","blaze","slime","may-quai","go","bot-xuong"]) else 0)
