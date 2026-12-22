import re, pathlib, subprocess, os, shutil, json
G=pathlib.Path(__file__).resolve().parents[3]; O=pathlib.Path(__file__).resolve().parent
dp=G/'datapacks/phuphep'
am=set()
for f in dp.rglob('*.mcfunction'):
    for l in f.read_text(encoding='utf8').splitlines():
        for m in re.finditer(r'playsound (?:minecraft:)?([a-z0-9_.]+)',l): am.add(m[1])
for f in (dp/'data/dq/enchantment').glob('*.json'):
    def di(x):
        if isinstance(x,dict):
            for k,v in x.items():
                if k=='sound':
                    for s in (v if isinstance(v,list) else [v]):
                        if isinstance(s,str): am.add(s.replace('minecraft:',''))
                di(v)
        elif isinstance(x,list): [di(y) for y in x]
    di(json.loads(f.read_text(encoding='utf8')))
ham=len(list((dp/'data/dq/function/phep').rglob('*.mcfunction')))
# bảng loot trong jar mod dùng enchant_randomly / enchant_with_levels mà không ghi options, chưa bị datapack nào của mình đè
import zipfile
def thieu(n):
    if isinstance(n,dict):
        if str(n.get('type') or n.get('function') or '').removeprefix('minecraft:') in ('enchant_randomly','enchant_with_levels') and 'options' not in n: return True
        return any(map(thieu,n.values()))
    return isinstance(n,list) and any(map(thieu,n))
bang=set()
for j in [*(G/'server-mods-moi').glob('*.jar'),*(G/'server-datapacks-moi').glob('*.zip')]:
    with zipfile.ZipFile(j) as z:
        for n in z.namelist():
            q=n.split('/')
            if n.startswith('data/') and n.endswith('.json') and len(q)>3 and q[2]=='loot_table' and not any((d/n).exists() for d in (G/'datapacks').iterdir()) and thieu(json.loads(z.read(n))): bang.add(q[1]+':'+'/'.join(q[3:])[:-5])
(O/'src/dqthu/Du.java').write_text('package dqthu;\nfinal class Du {\n\tstatic final String AM = "%s";\n\tstatic final int HAM = %d;\n\tstatic final String BANG = "%s";\n}\n'%(' '.join(sorted(am)),ham,' '.join(sorted(bang))),encoding='utf8',newline='\n')
k=O/'src/dqthu/KiemPhep.java'; t=k.read_text(encoding='utf8')
t=t.replace('Integer.getInteger("dq.soham", 48)','Du.HAM')
t=re.sub(r'private static final String AM = .*?""".strip\(\);','private static final String AM = Du.AM;',t,flags=re.S)
k.write_text(t,encoding='utf8',newline='\n')
# hai mixin giao cho mod canbang: dịch kèm vào mod kiểm (chỉ đổi tên gói) để thử đúng mã sẽ giao; canbang có rồi thì thôi
MX=O/'src/dqthu/mixin'; shutil.rmtree(MX,ignore_errors=True); MX.mkdir(parents=True)
mx=[f for f in sorted((O.parent/'ghep-canbang').glob('*.java')) if not (G/'mod/canbang/src/dqcanbang/mixin'/f.name).exists()]
for f in mx: (MX/f.name).write_text(f.read_text(encoding='utf8').replace('package dqcanbang.mixin;','package dqthu.mixin;'),encoding='utf8',newline='\n')
(O/'dqthu.mixins.json').write_text(json.dumps({"required":True,"package":"dqthu.mixin","compatibilityLevel":"JAVA_25","mixins":[f.stem for f in mx],"injectors":{"defaultRequire":1}}),encoding='utf8')
(O/'fabric.mod.json').write_text(json.dumps({"schemaVersion":1,"id":"dq_kiemphep","version":"0.0.1","name":"Kiem phep","environment":"server","entrypoints":{"server":["dqthu.KiemPhep"]},"mixins":["dqthu.mixins.json"],"depends":{"fabric-api":"*"}}),encoding='utf8')
J='C:/Program Files/Java/jdk-25.0.5/bin/'
cp=';'.join(str(x) for x in (G/'bridge/lib').glob('*.jar'))
out=O/'out'; shutil.rmtree(out,ignore_errors=True); out.mkdir()
r=subprocess.run([J+'javac.exe','-proc:none','-encoding','UTF-8','--release','25','-cp',cp,'-d',str(out),str(k),str(O/'src/dqthu/Du.java'),*map(str,MX.glob('*.java'))],capture_output=True,text=True,encoding='utf8',timeout=300)
print(r.stderr[-6000:]);
if r.returncode: raise SystemExit(1)
shutil.copy(O/'fabric.mod.json',out); shutil.copy(O/'dqthu.mixins.json',out); d=O/'dist'; d.mkdir(exist_ok=True)
subprocess.run([J+'jar.exe','--create','--file',str(d/'dq-kiemphep.jar'),'-C',str(out),'.'],check=True,timeout=60)
print('xong',ham,'ham',len(am),'am',len(bang),'bang loot')
