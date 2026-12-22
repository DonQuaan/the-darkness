"""Thử bộ cài trong hồ sơ người dùng giả (tên có dấu), không đụng máy thật. Chạy sau tools/goi_cai.py: python -X utf8 cai-dat/thu.py"""
import json,os,pathlib,shutil,subprocess,threading,http.server,functools
R=pathlib.Path(__file__).resolve().parent.parent; T=R/'.ai-tmp'/'thu-cai'/'Nguyễn Test'; W=R/'.ai-tmp'/'thu-cai'/'web'
shutil.rmtree(T.parent,ignore_errors=True); shutil.copytree(R/'tai',W)
g=json.loads((W/'goi.json').read_text('utf8'))
g['files']=sorted([f for f in g['files'] if f['path'].startswith('mods/')],key=lambda f:f['size'])[:5]+[f for f in g['files'] if 'duongham' in f['path'] or not f['path'].startswith('mods/')]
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
print('TAT CA DAT')
