"""Thử bộ cài trong hồ sơ người dùng giả (tên có dấu), không đụng máy thật. Chạy sau tools/goi_cai.py: python -X utf8 cai-dat/thu.py"""
import json,os,pathlib,shutil,subprocess,threading,http.server,functools
R=pathlib.Path(__file__).resolve().parent.parent; T=R/'.ai-tmp'/'thu-cai'/'Nguyễn Test'; W=R/'.ai-tmp'/'thu-cai'/'web'
shutil.rmtree(T.parent,ignore_errors=True); shutil.copytree(R/'tai',W)
g=json.loads((W/'goi.json').read_text('utf8'))
nho=lambda loai,k:sorted([f for f in g['files'] if f['path'].startswith(loai)],key=lambda f:f['size'])[:k] # vài tệp nhỏ nhất là đủ thử, khỏi tải cả bộ 5 lần
g['files']=nho('mods/',5)+[f for f in g['files'] if 'duongham' in f['path']]+nho('resourcepacks/',3)+nho('shaderpacks/',1)
co={f['path'].split('/')[1] for f in g['files'] if f['path'].startswith('resourcepacks/')}
for k in('goiHinh','goiLech'):g[k]=[t for t in g[k] if t in co]
(W/'goi.json').write_text(json.dumps(g),'utf8')
s=http.server.ThreadingHTTPServer(('127.0.0.1',0),functools.partial(http.server.SimpleHTTPRequestHandler,directory=str(W)))
s.RequestHandlerClass.log_message=lambda *a:None
http.server.SimpleHTTPRequestHandler.log_message=lambda *a:None
threading.Thread(target=s.serve_forever,daemon=True).start()
def moi(ten):
    d=T/ten
    for x in('Roaming','Local','Desktop'):(d/x).mkdir(parents=True)
    return d
def chay(d,ps1=False):
    e=dict(os.environ,APPDATA=str(d/'Roaming'),LOCALAPPDATA=str(d/'Local'),USERPROFILE=str(d),DQ_THU='1',DQ_GOC=f'http://127.0.0.1:{s.server_port}')
    lenh=['powershell.exe','-Command',f"if((Get-ExecutionPolicy) -ne 'AllSigned'){{Set-ExecutionPolicy -Scope Process Bypass}}; & '{str(W/'CaiMod-DQ.ps1').replace(chr(39),chr(39)*2)}'"] if ps1 else [str(W/'CaiMod-DQ.bat')] # đúng lệnh của mục Run with PowerShell
    p=subprocess.run(lenh,env=e,capture_output=True,timeout=300)
    print('--',d.name,'exit',p.returncode); print('\n'.join('   '+l for l in p.stdout.decode('utf8','replace').splitlines() if l.strip())); return p.returncode
def la(d,jar='sodium-khac.jar'):
    m=d/'Roaming/.minecraft/mods'; m.mkdir(parents=True); (m/jar).write_bytes(b'x'); (m.parent/'versions').mkdir(); return m
def prism(d):
    p=d/'Roaming/PrismLauncher'; p.mkdir(); (p/'prismlauncher.cfg').write_text('[General]\nInstanceDir=instances\n'); (p/'prismlauncher.exe').write_bytes(b''); return p
g['files']=list({f['path']:f for f in g['files']}.values()); (W/'goi.json').write_text(json.dumps(g),'utf8'); n=len([f for f in g['files'] if f['path'].startswith('mods/')])
a=moi('a prism+modpack'); prism(a); m=la(a); assert chay(a)==0
assert [x.name for x in m.iterdir()]==['sodium-khac.jar'] and not (m.parent/'mods-cu').exists(); i=a/'Roaming/PrismLauncher/instances/dq-server/minecraft/mods'; assert len(list(i.iterdir()))==n
assert chay(a)==0 and len(list(i.iterdir()))==n and not (i.parent/'mods-cu').exists()
b=moi('b chỉ minecraft'); m=la(b); assert chay(b)==0
assert len(list(m.iterdir()))==n and len(list((m.parent/'mods-cu').rglob('*.jar')))==1
c=moi('c prism + đã cài'); prism(c); m=la(c,'duongham-1.0.0.jar'); assert chay(c)==0 and len(list(m.iterdir()))==n
d=moi('d không có gì'); assert chay(d)==1
e=moi('e bản ps1'); prism(e); m=la(e); assert chay(e,True)==0 and len(list((e/'Roaming/PrismLauncher/instances/dq-server/minecraft/mods').iterdir()))==n
# gói hình, cấu hình, shader: đặt đúng lần đầu, lần sau không đè lên thứ người chơi đã chỉnh
def dong(d,k):return next((l.split(':',1)[1] for l in (d/'options.txt').read_text('utf8').splitlines() if l.startswith(k+':')),None)
def iris(d):return dict(l.split('=',1) for l in (d/'config/iris.properties').read_text('utf8').splitlines() if '=' in l)
g0=i.parent; hinh=[f'file/{t}' for t in g['goiHinh']]; lech=[f'file/{t}' for t in g['goiLech']]
assert json.loads(dong(g0,'resourcePacks'))==['vanilla','fabric']+hinh and json.loads(dong(g0,'incompatibleResourcePacks'))==lech
assert all((g0/f['path']).is_file() for f in g['files']+g['cauHinh']); I=iris(g0); assert I['shaderPack']=='ComplementaryUnbound_r5.10.1.zip' and I['enableShaders'] in('true','false')
f=moi('f người chơi đã chỉnh'); m=la(f,'duongham-1.2.1.jar'); q=m.parent; (q/'config').mkdir()
(q/'options.txt').write_text('fov:0.5\nresourcePacks:["vanilla","file/Của tôi.zip","file/dq-cu.zip"]\nincompatibleResourcePacks:["file/Của tôi.zip"]\n','utf8')
(q/'config/iris.properties').write_text('shaderPack=BSL.zip\nenableShaders=false\n','utf8')
rieng=next(x for x in g['cauHinh'] if 'iris' not in x['path'])
if rieng:(q/rieng['path']).parent.mkdir(parents=True,exist_ok=True); (q/rieng['path']).write_text('cua toi','utf8')
for _ in range(2): # chạy lại lần hai không được đổi thêm gì
    assert chay(f)==0; assert json.loads(dong(q,'resourcePacks'))==['vanilla','file/Của tôi.zip']+hinh and dong(q,'fov')=='0.5'
    assert json.loads(dong(q,'incompatibleResourcePacks'))==lech+['file/Của tôi.zip']
    assert iris(q)=={'shaderPack':'BSL.zip','enableShaders':'false'} and (not rieng or (q/rieng['path']).read_text('utf8')=='cua toi')
h=g0/'config/iris.properties'; h.write_text(h.read_text('utf8').replace('enableShaders='+I['enableShaders'],'enableShaders=nguoi-choi-doi'),'utf8'); assert chay(a)==0 and iris(g0)['enableShaders']=='nguoi-choi-doi'
print('TAT CA DAT')
