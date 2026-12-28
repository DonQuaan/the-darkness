"""Thử bộ cài trong hồ sơ người dùng giả (tên có dấu), không đụng máy thật. Chạy sau tools/goi_cai.py: python -X utf8 cai-dat/thu.py
--nguon: chỉ thử nguồn khi chưa dựng lại gói (bỏ phép so với tai/ và mods-cho-ban-be.zip); vẫn cần tai/ để lấy danh sách mod."""
import hashlib,html,json,os,pathlib,re,shutil,subprocess,sys,threading,http.server,functools,winreg,zipfile
R=pathlib.Path(__file__).resolve().parent.parent; T=R/'.ai-tmp'/'thu-cai'/'Nguyễn Test'; W=R/'.ai-tmp'/'thu-cai'/'web'
NGUON='--nguon' in sys.argv
# trang tải và trang hướng dẫn ai cũng mở được: không được có toạ độ hay chỉ đường tới căn cứ, máy farm, nhà ai. Toạ độ chỉ ghi trong sách trong game
LO=re.compile(r'\b[xz](?:\s*[=:]\s*|\s+)[-−]?\d{2,}|(?<![\w.])[-−]\d{3,}|\d{3,}\s*,\s*\d{1,3}\s*,\s*\d{3,}|khối về phía|cách Bảng Dự Án',re.I)
def lo(tep): return [m.group() for m in LO.finditer(html.unescape(re.sub(r'(?s)<(style|script)>.*?</\1>','',tep.read_text('utf8'))))]
for c in('cột Home ở x -123, y 64','z=-456','-123 64 -456','khoảng 45 khối về phía đông'): assert LO.search(c),f'phép kiểm toạ độ hỏng: {c}'
for ten in('huong-dan.html','index.html'):
    for tep in [R/'cai-dat'/ten]+([] if NGUON else [R/'tai'/ten]): assert not lo(tep),f'{tep.relative_to(R)} lộ toạ độ: {lo(tep)}'
shutil.rmtree(T.parent,ignore_errors=True); shutil.copytree(R/'tai',W)
sys.dont_write_bytecode=True; sys.path.insert(0,str(R/'tools')); from goi_client import BAN_CAN,LOADER,MC,PACK_VERSION,bo_cai,phan_kem
lock=json.loads((R/'mods.lock.json').read_text('utf8'))
hd_nguon=phan_kem(lock['client'],[['resourcepacks',s,f] for s,_,f in lock['datapack'] if f]+lock['goi'],R/'mod'/'dist',R/'them-client')[2]
for ten,data in bo_cai().items(): (W/ten).write_bytes(data) # thử đúng cai-dat.ps1 đang sửa, không phải bản đã dựng sẵn trong tai/
g=json.loads((W/'goi.json').read_text('utf8'))
nho=lambda loai,k:sorted([f for f in g['files'] if f['path'].startswith(loai)],key=lambda f:f['size'])[:k] # vài tệp nhỏ nhất là đủ thử, khỏi tải cả bộ 5 lần
g['files']=nho('mods/',5)+[f for f in g['files'] if f['path'].startswith('mods/the-darkness-')]+nho('resourcepacks/',3)+nho('shaderpacks/',1)
assert sum(f['path'].startswith('mods/the-darkness-') for f in g['files'])>=1,'gói thử thiếu jar the-darkness'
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
KHOA=r'Software\dq-thu-cai' # khoá thử riêng: bộ cài chạy thử không bao giờ đụng lựa chọn card đồ hoạ thật
def xoa_khoa():
    for k in(KHOA+r'\gpu',KHOA):
        try: winreg.DeleteKey(winreg.HKEY_CURRENT_USER,k)
        except OSError: pass
def gpu():
    with winreg.OpenKey(winreg.HKEY_CURRENT_USER,KHOA+r'\gpu') as k: return {v[0].lower():v[1] for v in(winreg.EnumValue(k,i) for i in range(winreg.QueryInfoKey(k)[1]))}
xoa_khoa()
def chay(d,ps1=False,may=None):
    e=dict(os.environ,APPDATA=str(d/'Roaming'),LOCALAPPDATA=str(d/'Local'),USERPROFILE=str(d),DQ_THU='1',DQ_GOC=f'http://127.0.0.1:{s.server_port}',DQ_MAY=str(may or ''),DQ_GPU_KHOA='HKCU:\\'+KHOA+r'\gpu')
    lenh=['powershell.exe','-Command',f"if((Get-ExecutionPolicy) -ne 'AllSigned'){{Set-ExecutionPolicy -Scope Process Bypass}}; & '{str(W/'CaiMod-DQ.ps1').replace(chr(39),chr(39)*2)}'"] if ps1 else [str(W/'CaiMod-DQ.bat')] # đúng lệnh của mục Run with PowerShell
    p=subprocess.run(lenh,env=e,capture_output=True,timeout=300)
    chay.ra=p.stdout.decode('utf8','replace')
    print('--',d.name,'exit',p.returncode); print('\n'.join('   '+l for l in chay.ra.splitlines() if l.strip())); return p.returncode
def la(d,jar='sodium-khac.jar'):
    m=d/'Roaming/.minecraft/mods'; m.mkdir(parents=True); (m/jar).write_bytes(b'x'); (m.parent/'versions').mkdir(); return m
def prism(d):
    p=d/'Roaming/PrismLauncher'; p.mkdir(); (p/'prismlauncher.cfg').write_text('[General]\nInstanceDir=instances\n'); (p/'prismlauncher.exe').write_bytes(b''); return p
bv=b'ban ve thu'; (W/'schematics').mkdir(exist_ok=True); (W/'schematics/thu.litematic').write_bytes(bv) # chưa có bản vẽ thật vẫn phải thử đường này
g['banVe']=g.get('banVe',[])+[{'path':'schematics/thu.litematic','url':'schematics/thu.litematic','size':len(bv),'sha512':hashlib.sha512(bv).hexdigest(),'tuyChon':True}]
g['files']=list({f['path']:f for f in g['files']}.values()); (W/'goi.json').write_text(json.dumps(g),'utf8'); n=len([f for f in g['files'] if f['path'].startswith('mods/')])
a=moi('a prism+modpack'); prism(a); m=la(a); assert chay(a)==0
assert [x.name for x in m.iterdir()]==['sodium-khac.jar'] and not (m.parent/'mods-cu').exists(); i=a/'Roaming/PrismLauncher/instances/dq-server/minecraft/mods'; assert len(list(i.iterdir()))==n
assert chay(a)==0 and len(list(i.iterdir()))==n and not (i.parent/'mods-cu').exists()
b=moi('b chỉ minecraft'); m=la(b); assert chay(b)==0
assert len(list(m.iterdir()))==n and len(list((m.parent/'mods-cu').rglob('*.jar')))==1
assert 'XONG!' not in chay.ra and 'thường đã chọn sẵn' not in chay.ra and 'CHƯA thêm được vào launcher' in chay.ra # không có hồ sơ launcher thì không báo như đã xong
# launcher chính thức: bản Microsoft Store dùng tệp hồ sơ tên khác; có tệp nào ghi tệp đó
HS=('launcher_profiles.json','launcher_profiles_microsoft_store.json'); cu={'profiles':{'cu':{'name':'cũ','lastVersionId':'1.21'}},'version':3}
for ten,co_tep in (('s chỉ Store',HS[1:]),('t cả hai',HS)):
    d=moi(ten); mc=d/'Roaming/.minecraft'; (mc/'mods').mkdir(parents=True); (mc/'mods/cua-toi.jar').write_bytes(b'x')
    for x in co_tep:(mc/x).write_text(json.dumps(cu),'utf8')
    for _ in range(2): assert chay(d)==0 and 'XONG!' in chay.ra and 'thường đã chọn sẵn' in chay.ra
    rieng_mc=mc/'home/Server-DQ'
    assert len(list((rieng_mc/'mods').iterdir()))==n and [x.name for x in(mc/'mods').iterdir()]==['cua-toi.jar'] and not(mc/'mods-cu').exists()
    assert sorted(x.name for x in mc.glob('launcher_profiles*.json'))==sorted(co_tep)
    for x in co_tep:
        p=json.loads((mc/x).read_text('utf8'))['profiles']; v=p['dq-server']['lastVersionId']
        assert p['cu']==cu['profiles']['cu'] and (mc/'versions'/v/f'{v}.json').is_file() and os.path.samefile(p['dq-server']['gameDir'],rieng_mc)
        assert json.loads((mc/(x+'.truoc-dq')).read_text('utf8'))==cu,'chạy lần hai đè mất bản sao lưu trước khi cài'
d=moi('u chính thức đã cài'); mc=d/'Roaming/.minecraft'; (mc/'mods').mkdir(parents=True); (mc/'mods/the-darkness-1.0.0.jar').write_bytes(b'x'); (mc/HS[0]).write_text(json.dumps(cu),'utf8')
assert chay(d)==0 and len(list((mc/'mods').iterdir()))==n and not(mc/'home').exists() and 'gameDir' not in json.loads((mc/HS[0]).read_text('utf8'))['profiles']['dq-server']
# chạy lại không đoán lại thư mục chơi: đã cài ở gốc thì dù người chơi đổi bộ mod trong đó vẫn ở gốc
shutil.rmtree(mc/'mods'); (mc/'mods').mkdir(); (mc/'mods/goi-khac.jar').write_bytes(b'x'); assert chay(d)==0
assert not(mc/'home').exists() and 'gameDir' not in json.loads((mc/HS[0]).read_text('utf8'))['profiles']['dq-server']
# thiết lập người chơi đã đặt cho bản chơi còn nguyên qua lần chạy lại; RAM theo đúng luật nâng/hạ
def ho(): return json.loads((mc/HS[0]).read_text('utf8'))['profiles']['dq-server']
def dat_ho(**k):
    j=json.loads((mc/HS[0]).read_text('utf8')); j['profiles']['dq-server'].update(k); (mc/HS[0]).write_text(json.dumps(j),'utf8')
dat_ho(javaArgs='-Xmx10240M -XX:+CuaToi',resolution={'width':1280,'height':720},name='Ten rieng')
assert chay(d,may=32)==0 and ho()['javaArgs']=='-Xmx10240M -XX:+CuaToi -XX:+UseCompactObjectHeaders' and ho()['resolution']=={'width':1280,'height':720} and ho()['name']=='Ten rieng', ho()
assert chay(d,may=8)==0 and ho()['javaArgs']=='-Xmx3584M -XX:+CuaToi -XX:+UseCompactObjectHeaders', ho()
dat_ho(javaArgs='-Xmx2G'); assert chay(d,may=16)==0 and ho()['javaArgs']=='-Xmx6144M -XX:+UseCompactObjectHeaders', ho()
# đã cài ở thư mục riêng, sau đó có thêm Legacy: giữ gameDir; gốc đang có bộ mod khác thì để yên, chưa có gì thì đặt cả hai nơi
def legacy(d): t=d/'Roaming/.tlauncher'; t.mkdir(); (t/'legacy.properties').write_text('login.version=1.21\n','utf8'); return t/'legacy.properties'
for ten,goc_co_mod in (('v legacy, gốc có mod khác',True),('w legacy, gốc trống',False)):
    d=moi(ten); mc=d/'Roaming/.minecraft'; (mc/'mods').mkdir(parents=True); (mc/'mods/cua-toi.jar').write_bytes(b'x'); (mc/HS[0]).write_text(json.dumps(cu),'utf8')
    assert chay(d)==0; rieng_mc=mc/'home/Server-DQ'
    if not goc_co_mod: (mc/'mods/cua-toi.jar').unlink()
    lg=legacy(d); assert chay(d)==0 and os.path.samefile(json.loads((mc/HS[0]).read_text('utf8'))['profiles']['dq-server']['gameDir'],rieng_mc) and len(list((rieng_mc/'mods').iterdir()))==n
    if goc_co_mod: assert [x.name for x in(mc/'mods').iterdir()]==['cua-toi.jar'] and not(mc/'mods-cu').exists() and 'login.version=1.21' in lg.read_text('utf8') and 'Để yên' in chay.ra
    else: assert len(list((mc/'mods').iterdir()))==n and 'login.version=1.21' not in lg.read_text('utf8')
# hai tệp hồ sơ trỏ hai thư mục khác nhau (một bên ở gốc, bên Store người chơi tự đặt chỗ): cả hai nơi đều được cập nhật
d=moi('y hai hồ sơ'); mc=d/'Roaming/.minecraft'; (mc/'mods').mkdir(parents=True); (mc/'mods/the-darkness-1.0.0.jar').write_bytes(b'x')
kho2=d/'cho khác'; (kho2/'mods').mkdir(parents=True); (kho2/'mods/the-darkness-1.3.0.jar').write_bytes(b'x')
(mc/HS[0]).write_text(json.dumps({'profiles':{'dq-server':{'name':'a','lastVersionId':'cu'}}}),'utf8')
(mc/HS[1]).write_text(json.dumps({'profiles':{'dq-server':{'name':'b','lastVersionId':'cu','gameDir':str(kho2)}}}),'utf8')
assert chay(d)==0 and len(list((mc/'mods').iterdir()))==n and len(list((kho2/'mods').iterdir()))==n and not(kho2/'mods/the-darkness-1.3.0.jar').exists()
assert 'gameDir' not in json.loads((mc/HS[0]).read_text('utf8'))['profiles']['dq-server']
# một thư mục trên ổ đã rút: thư mục còn lại vẫn được đặt mod
d=moi('y2 ổ đã rút'); mc=d/'Roaming/.minecraft'; (mc/'mods').mkdir(parents=True); (mc/'mods/the-darkness-1.0.0.jar').write_bytes(b'x')
o=next(c for c in 'QRSTUVW' if not os.path.exists(c+':\\'))
(mc/HS[0]).write_text(json.dumps({'profiles':{'dq-server':{'name':'a','lastVersionId':'cu','gameDir':o+':\\game'}}}),'utf8')
(mc/HS[1]).write_text(json.dumps({'profiles':{'dq-server':{'name':'b','lastVersionId':'cu','gameDir':str(mc)}}}),'utf8')
assert chay(d)==0 and len(list((mc/'mods').iterdir()))==n and 'Không đặt được mod vào' in chay.ra
# Legacy tách theo family cùng launcher chính thức: bản khai chính thức phải trỏ đúng chỗ đặt mod, kể cả bản khai cũ đang thiếu gameDir
for ten,san in (('z family mới',None),('z family bản khai cũ',{'name':'a','lastVersionId':'cu'})):
    d=moi(ten); mc=d/'Roaming/.minecraft'; (mc/'versions').mkdir(parents=True)
    (mc/HS[0]).write_text(json.dumps({'profiles':{'dq-server':san} if san else cu['profiles']}),'utf8')
    lg=legacy(d); lg.write_text('login.version=1.21\nminecraft.gamedir.separate=family\n','utf8')
    fam=mc/'home/Server-DQ'
    for _ in range(2): assert chay(d)==0 and os.path.samefile(json.loads((mc/HS[0]).read_text('utf8'))['profiles']['dq-server']['gameDir'],fam) and len(list((fam/'mods').iterdir()))==n and not(mc/'mods').exists()
# card đồ hoạ: chạy bằng quyền admin khác thì vẫn ghi vào khoá của người đang dùng máy
khoi=re.search(r'(?ms)^function KhoaCard.*?^}',(R/'cai-dat'/'cai-dat.ps1').read_text('utf-8-sig')).group()
def khoa_card(sid): return subprocess.run(['powershell.exe','-NoProfile','-Command',f"$env:DQ_GPU_KHOA=$null; $Thu=$false\n{khoi}\nKhoaCard"],env=dict(os.environ,DQ_SID=sid),capture_output=True,text=True,check=True,timeout=60).stdout.strip()
assert khoa_card('S-1-5-21-1-2-3-1001')==r'Registry::HKEY_USERS\S-1-5-21-1-2-3-1001\Software\Microsoft\DirectX\UserGpuPreferences'
assert khoa_card('')==r'HKCU:\Software\Microsoft\DirectX\UserGpuPreferences'==khoa_card('x\'; rm')
assert "'DQ_SID'" in (R/'cai-dat'/'cai-dat.ps1').read_text('utf-8-sig'), 'mất bước truyền SID qua lần nâng quyền'
c=moi('c prism + đã cài'); prism(c); m=la(c,'duongham-1.0.0.jar'); assert chay(c)==0 and len(list(m.iterdir()))==n
# cập nhật từ gói cũ (nhiều jar riêng) và từ jar gộp: nhận ra đúng bản đang chơi, gỡ hết jar cũ kẻo trùng mod, đổi tên tại chỗ
def chu(s): b=s.encode(); return len(b).to_bytes(2,'big')+b
for ten,cac_jar in (('h gói cũ',('duongham-1.6.1.jar','dq-canbang-1.0.jar','dq-ruong-1.0.jar')),('i jar gộp',('the-darkness-1.0.0.jar','shut-up-dead-entities-1.3.1.jar'))):
    d=moi(ten); ins=prism(d)/'instances/cua-toi'; m=ins/'minecraft/mods'; m.mkdir(parents=True)
    for x in cac_jar:(m/x).write_bytes(b'x')
    (ins/'instance.cfg').write_text('[General]\nname=Server bạn bè (example.com)\n','utf8')
    sd=m.parent/'servers.dat'; sd.write_bytes(b'\x0a\x00\x00\x09'+chu('servers')+b'\x0a\x00\x00\x00\x01\x08'+chu('name')+chu('Server bạn bè')+b'\x08'+chu('ip')+chu('example.com')+b'\x00\x00'); cu_sd=sd.read_bytes()
    assert chay(d)==0 and not (ins.parent/'dq-server').exists() and len(list(m.iterdir()))==n and not any((m/x).exists() for x in cac_jar)
    assert sorted(x.name for x in (m.parent/'mods-cu').rglob('*.jar'))==sorted(cac_jar)
    assert 'name=The Darkness (example.com)' in (ins/'instance.cfg').read_text('utf8') and ins.is_dir() # chỉ đổi tên hiển thị, thư mục giữ nguyên
    assert sd.read_bytes()==cu_sd # tên mục server giữ nguyên: JourneyMap đặt thư mục bản đồ theo tên đó
    assert (m.parent/'schematics/thu.litematic').read_bytes()==bv
# bộ cài CŨ (bản 1.3.0, còn trên máy bạn bè) đọc goi.json ở tên miền cũ, chạy HAI lần: không được sinh instance thứ hai hay bỏ .minecraft
ps_cu=subprocess.run(['git','-C',str(R),'show','v1.3.0:cai-dat/cai-dat.ps1'],capture_output=True,check=True,timeout=60).stdout.decode('utf8')
dau_ps='# Chuột phải vào file này, chọn Run with PowerShell. #--PS--#\n$env:DQ_FILE = $PSCommandPath\n#--PS--#\n'
goi_moi=(W/'goi.json').read_bytes(); ps_moi=(W/'CaiMod-DQ.ps1').read_bytes()
(W/'CaiMod-DQ.ps1').write_bytes(b'\xef\xbb\xbf'+(dau_ps+ps_cu.replace('@@GOC@@','https://files.example.com')).replace('\r\n','\n').replace('\n','\r\n').encode('utf8'))
them=json.loads((W/'goi-cu-them.json').read_text('utf8'))
def may_cu(ten):
    d=moi(ten); ins=prism(d)/'instances/cua-toi'; m=ins/'minecraft/mods'; m.mkdir(parents=True); (m/'duongham-1.6.1.jar').write_bytes(b'x')
    (ins/'instance.cfg').write_text('[General]\nname=Của tôi\n','utf8'); return d,m,la(d,'duongham-1.6.1.jar')
def goi_cu(co_them):
    x=json.loads(goi_moi); x['files']+=[them] if co_them else []; (W/'goi.json').write_text(json.dumps(x),'utf8')
goi_cu(False); d,m,chung=may_cu('j cũ không giữ chỗ') # đối chứng: không có jar giữ chỗ thì lần hai đẻ instance thứ hai
assert chay(d,True)==0 and chay(d,True)==0 and (d/'Roaming/PrismLauncher/instances/dq-server').is_dir(),'đối chứng không còn tái hiện lỗi'
goi_cu(True); d,m,chung=may_cu('k cũ có giữ chỗ')
for _ in range(2):
    assert chay(d,True)==0 and not (d/'Roaming/PrismLauncher/instances/dq-server').exists()
    for x in (m,chung): assert (x/'duongham-da-gop.jar').is_file() and len(list(x.glob('the-darkness-*.jar')))==1 and len(list(x.iterdir()))==n+1
(W/'goi.json').write_bytes(goi_moi); (W/'CaiMod-DQ.ps1').write_bytes(ps_moi)
assert chay(d)==0 and not (d/'Roaming/PrismLauncher/instances/dq-server').exists()
for x in (m,chung): assert not (x/'duongham-da-gop.jar').exists() and len(list(x.glob('the-darkness-*.jar')))==1 and len(list(x.iterdir()))==n and (x.parent/'mods-cu').is_dir()
d=moi('d không có gì'); assert chay(d)==1
e=moi('e bản ps1'); prism(e); m=la(e); assert chay(e,True)==0 and len(list((e/'Roaming/PrismLauncher/instances/dq-server/minecraft/mods').iterdir()))==n
# gói hình, cấu hình, shader: đặt đúng lần đầu, lần sau không đè lên thứ người chơi đã chỉnh
def dong(d,k):return next((l.split(':',1)[1] for l in (d/'options.txt').read_text('utf8').splitlines() if l.startswith(k+':')),None)
def iris(d):return dict(l.split('=',1) for l in (d/'config/iris.properties').read_text('utf8').splitlines() if '=' in l)
g0=i.parent; hinh=[f'file/{t}' for t in g['goiHinh']]; lech=[f'file/{t}' for t in g['goiLech']]
assert json.loads(dong(g0,'resourcePacks'))==['vanilla','fabric']+hinh and json.loads(dong(g0,'incompatibleResourcePacks'))==lech
assert all((g0/f['path']).is_file() for f in g['files']+g['cauHinh']); I=iris(g0); assert I['shaderPack']=='ComplementaryUnbound_r5.10.1.zip' and I['enableShaders']=='false','shader phải tắt sẵn'
assert dong(g0,'renderDistance')=='8' and dong(g0,'particles')=='1' and dong(g0,'version'),'máy mới thiếu cài đặt mặc định'
f=moi('f người chơi đã chỉnh'); m=la(f,'duongham-1.2.1.jar'); q=m.parent; (q/'config').mkdir()
(q/'options.txt').write_text('fov:0.5\nresourcePacks:["vanilla","file/Của tôi.zip","file/dq-cu.zip"]\nincompatibleResourcePacks:["file/Của tôi.zip"]\n','utf8')
(q/'config/iris.properties').write_text('shaderPack=BSL.zip\nenableShaders=false\n','utf8')
rieng=next(x for x in g['cauHinh'] if 'iris' not in x['path'])
if rieng:(q/rieng['path']).parent.mkdir(parents=True,exist_ok=True); (q/rieng['path']).write_text('cua toi','utf8')
for _ in range(2): # chạy lại lần hai không được đổi thêm gì
    assert chay(f)==0; assert json.loads(dong(q,'resourcePacks'))==['vanilla','file/Của tôi.zip']+hinh and dong(q,'fov')=='0.5' and dong(q,'renderDistance') is None and dong(q,'particles') is None
    assert json.loads(dong(q,'incompatibleResourcePacks'))==lech+['file/Của tôi.zip']
    assert iris(q)=={'shaderPack':'BSL.zip','enableShaders':'false'} and (not rieng or (q/rieng['path']).read_text('utf8')=='cua toi')
h=g0/'config/iris.properties'; h.write_text(h.read_text('utf8').replace('enableShaders='+I['enableShaders'],'enableShaders=nguoi-choi-doi'),'utf8'); assert chay(a)==0 and iris(g0)['enableShaders']=='nguoi-choi-doi'
# nhoè theo nhịp tim: mức gốc của mod thì hạ về 0, người chơi tự chỉnh số khác thì giữ
h=g0/'config/enhancedvisuals-client.json'; assert '"heartbeatBlurIntensity": 0.0' in h.read_text('utf8')
for truoc,sau in (('50.0','0.0'),('20.0','20.0')): h.write_text('{"handlers":{"heartbeat":{"heartbeatBlurIntensity": '+truoc+',"a":50.0}}}','utf8'); assert chay(a)==0 and h.read_text('utf8')=='{"handlers":{"heartbeat":{"heartbeatBlurIntensity": '+sau+',"a":50.0}}}',truoc
# particle_core (hạt nhiều luồng) và nhịp lệnh BuildPrint: máy mới nhận bản của gói, máy cài từ trước được sửa một lần, người chơi chỉnh lại thì để yên
pc=g0/'config/particle_core_disabled_optimizations_v2.json'; nhip=g0/'config/voxelsprout/command_pace.json'
def js(f): return json.loads(f.read_text('utf-8-sig'))
assert js(pc)['disableOptimizations']==['ASYNC'] and js(nhip)['example.com']['opPerTick']==1
for x in(pc,nhip): (x.parent/(x.name+'.dq')).unlink(missing_ok=True)
khac={'opPerTick':20,'costFactor':1,'reader':2,'shortCommands':False}
pc.write_text(json.dumps({'_Disable_Optimizations_Options':{'ASYNC':'x'},'disableOptimizations':['MOVE']}),'utf8')
nhip.write_text(json.dumps({'khac.vn':khac,'example.com':{'opPerTick':10,'costFactor':4,'reader':2,'shortCommands':True}}),'utf8')
assert chay(a)==0 and js(pc)=={'_Disable_Optimizations_Options':{'ASYNC':'x'},'disableOptimizations':['MOVE','ASYNC']},js(pc)
assert js(nhip)=={'khac.vn':khac,'example.com':{'opPerTick':1,'costFactor':4,'reader':2,'shortCommands':True}},js(nhip)
for x,v in((pc,'{"disableOptimizations":["NONE"]}'),(nhip,'{"example.com":{"opPerTick":5,"costFactor":1,"reader":2,"shortCommands":false}}')): x.write_text(v,'utf8')
assert chay(a)==0 and pc.read_text('utf8')=='{"disableOptimizations":["NONE"]}' and '"opPerTick":5' in nhip.read_text('utf8'),'sửa lại lần hai, đè lựa chọn người chơi'
# tệp mặc định NONE của mod, chưa có mục cho server: thêm đủ
for x in(pc,nhip): (x.parent/(x.name+'.dq')).unlink()
pc.write_text('{"disableOptimizations":["NONE"]}','utf8'); nhip.write_text(json.dumps({'khac.vn':khac}),'utf8')
assert chay(a)==0 and js(pc)['disableOptimizations']==['ASYNC'] and js(nhip)=={'khac.vn':khac,'example.com':{'opPerTick':1,'costFactor':1,'reader':2,'shortCommands':False}},(js(pc),js(nhip))
# RAM: máy dưới 15 GB thì mức đặt tay cao hơn mức đích bị hạ (hướng dẫn cũ khuyên 6 GB cho mọi máy); từ 15 GB giữ mức người chơi tự đặt
def so(f,k): return int(next(l.split('=',1)[1] for l in f.read_text('utf8').splitlines() if l.startswith(k+'=')))
for may,san,dich,bao in ((8,6144,3584,2),(12,6144,4608,2),(8,3072,3584,0),(16,8192,8192,0)): # (GB máy, MB đặt sẵn, MB sau khi cài, số dòng báo hạ)
    d=moi(f'g ram {may} {san}'); ins=prism(d)/'instances/dq-server'; ins.mkdir(parents=True); (ins/'instance.cfg').write_text(f'[General]\nOverrideMemory=true\nMaxMemAlloc={san}\n','utf8')
    (d/'Roaming/.minecraft/versions').mkdir(parents=True); lg=d/'Roaming/.tlauncher/legacy.properties'; lg.parent.mkdir(); lg.write_text(f'minecraft.xmx={san}\n','utf8')
    assert chay(d,may=may)==0
    ra=(so(ins/'instance.cfg','MaxMemAlloc'),so(lg,'minecraft.xmx'),chay.ra.count('hạ RAM'))
    assert ra==(dich,dich,bao), f'máy {may} GB, đặt sẵn {san}: (Prism, Legacy, dòng báo) = {ra}, cần {(dich,dich,bao)}'
# card đồ hoạ: javaw.exe của launcher được đặt High performance, lựa chọn người dùng đã đặt thì giữ
d=moi('v card'); pr=prism(d); jp=[pr/'java/java-runtime-epsilon/bin/javaw.exe',pr/'java/zulu 25/bin/javaw.exe',d/'Roaming/.tlauncher/jvms/x/bin/javaw.exe']
for x in jp: x.parent.mkdir(parents=True); x.write_bytes(b'')
(d/'Roaming/.minecraft/versions').mkdir(parents=True)
xoa_khoa()
with winreg.CreateKey(winreg.HKEY_CURRENT_USER,KHOA+r'\gpu') as k: winreg.SetValueEx(k,str(jp[1]),0,winreg.REG_SZ,'GpuPreference=1;')
for _ in range(2): assert chay(d)==0
v=gpu(); assert [v.get(str(x).lower()) for x in jp]==['GpuPreference=2;','GpuPreference=1;','GpuPreference=2;'],v
# MultiMC và PolyMC: cùng định dạng Prism, cài vào bản chơi riêng, khai sẵn intermediary; .minecraft có mod khác thì để yên
d=moi('w multimc polymc'); mm=d/'MultiMC'; mm.mkdir(); (mm/'multimc.cfg').write_text('InstanceDir=instances\n','utf8'); (mm/'MultiMC.exe').write_bytes(b'')
pm=d/'Roaming/PolyMC'; pm.mkdir(); (pm/'polymc.cfg').write_text('[General]\n','utf8'); m=la(d)
for _ in range(2): assert chay(d)==0 and 'XONG!' in chay.ra and 'chọn Java 25' in chay.ra
assert [x.name for x in m.iterdir()]==['sodium-khac.jar']
for goc in(mm,pm):
    ins=goc/'instances/dq-server'; assert len(list((ins/'minecraft/mods').iterdir()))==n and not(ins/'minecraft/mods-cu').exists()
    ph={c['uid']:c['version'] for c in json.loads((ins/'mmc-pack.json').read_text('utf-8-sig'))['components']}
    assert ph=={'net.minecraft':g['minecraft'],'net.fabricmc.intermediary':g['minecraft'],'net.fabricmc.fabric-loader':g['fabric']},ph
    assert 'InstanceType=OneSix' in(ins/'instance.cfg').read_text('utf8') and 'MaxMemAlloc=' in(ins/'instance.cfg').read_text('utf8')
assert 'net.fabricmc.intermediary' not in(a/'Roaming/PrismLauncher/instances/dq-server/mmc-pack.json').read_text('utf-8-sig') # Prism giữ như cũ
# Modrinth App, CurseForge, ATLauncher: không tự cài được thì chỉ đường nhập tay
d=moi('x chỉ modrinth'); (d/'Roaming/ModrinthApp').mkdir(); (d/'Roaming/ModrinthApp/app.db').write_bytes(b'x')
(d/'curseforge/minecraft/Instances').mkdir(parents=True); (d/'Roaming/ATLauncher/instances').mkdir(parents=True)
assert chay(d)==1 and all(t in chay.ra for t in('Modrinth App','CurseForge App','ATLauncher','#launcher-khac'))
prism(d); assert chay(d)==0 and 'Modrinth App' in chay.ra
xoa_khoa()
# HUONG_DAN trong zip: chỗ nào bảo chép config cũng phải dặn không đè (bỏ qua tệp đã có, hoặc chỉ chép tệp chưa có)
hd=hd_nguon.decode('utf-8-sig').splitlines()
de=[l for l in hd if 'config' in l and 'chép' in l.lower() and 'Bỏ qua' not in l and 'chưa có' not in l]
assert not de, f'HUONG_DAN bảo chép đè config: {de}'
# ai phải cài lại: một con số duy nhất, không lớn hơn bản gói; trang tải lấy bằng @@CAN@@
so_ban=lambda x:[int(v) for v in x.split('.')]
assert so_ban(BAN_CAN)<=so_ban(PACK_VERSION) and f'Bản cũ hơn {BAN_CAN} không vào được server' in hd_nguon.decode('utf-8-sig') and '@@CAN@@' in (R/'cai-dat'/'index.html').read_text('utf8'), 'câu ai phải cài lại đang sai số bản'
# các bài trên chạy bản dựng từ nguồn: còn phải chắc gói đem đăng cũng là bản đó
if NGUON: print('TAT CA DAT (chỉ thử nguồn, CHƯA so với gói trong tai/)'); sys.exit()
z=zipfile.ZipFile(R/'mods-cho-ban-be.zip'); cu=[]
for ten,data in bo_cai().items():
    if not (R/'tai'/ten).is_file() or (R/'tai'/ten).read_bytes()!=data: cu.append(f'tai/{ten}')
    if ten not in z.namelist() or z.read(ten)!=data: cu.append(f'{ten} trong mods-cho-ban-be.zip')
if (R/'tai'/'huong-dan.html').read_bytes()!=(R/'cai-dat'/'huong-dan.html').read_bytes(): cu.append('tai/huong-dan.html')
# trang tải có ngày, dung lượng, danh sách mod điền lúc đóng gói: so phần chữ còn lại
dien={'BAN':PACK_VERSION,'CAN':BAN_CAN,'MC':MC,'FABRIC':LOADER}; mau=''.join(re.escape(x if i%2==0 else dien[x]) if i%2==0 or x in dien else '.*?' for i,x in enumerate(re.split('@@([A-Z_]+)@@',(R/'cai-dat'/'index.html').read_text('utf8'))))
if not re.fullmatch(mau,(R/'tai'/'index.html').read_text('utf8'),re.S): cu.append('tai/index.html')
if z.read('HUONG_DAN.txt')!=hd_nguon: cu.append('HUONG_DAN.txt trong mods-cho-ban-be.zip')
assert not cu, f'gói còn cũ so với nguồn ({", ".join(cu)}): chạy lại tools/goi_cai.py (tệp trong zip do tools/mods.py --chi-client đóng, chạy nó trước)'
print('TAT CA DAT')
