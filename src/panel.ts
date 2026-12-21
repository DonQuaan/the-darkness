export const PANEL_HTML = `<!doctype html>
<html lang="vi"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Quản trị server</title>
<style>
*{box-sizing:border-box;margin:0;padding:0}
body{background:#000;color:#fff;font:14px/1.5 ui-monospace,Consolas,monospace;padding:16px;max-width:1100px;margin:auto}
h1{font-size:16px}h2{font-size:13px;margin:16px 0 6px;text-transform:uppercase}
.row{display:flex;gap:8px;flex-wrap:wrap;align-items:center}
button,input{font:inherit;background:#000;color:#fff;border:1px solid #fff;padding:6px 12px}
button{cursor:pointer}button:hover{background:#fff;color:#000}button:disabled{opacity:.4;cursor:wait}
input{flex:1;min-width:160px}
pre{border:1px solid #fff;padding:8px;height:52vh;overflow:auto;white-space:pre-wrap;word-break:break-word;font-size:12px}
nav{display:flex;gap:4px;flex-wrap:wrap;margin-top:12px}nav button.on{background:#fff;color:#000}section{display:none}section.on{display:block}
select{font:inherit;background:#000;color:#fff;border:1px solid #fff;padding:6px}label{display:flex;justify-content:space-between;gap:12px;align-items:center;padding:4px 0;max-width:520px}label input,label select{flex:0 0 240px;min-width:0}
#out{height:auto;max-height:18vh;min-height:34px}
table{width:100%;border-collapse:collapse}td{border-bottom:1px solid #444;padding:4px 0}
td:last-child{text-align:right}td button{padding:2px 8px;margin-left:4px}
</style></head><body>
<div class="row" style="justify-content:space-between"><h1>QUẢN TRỊ SERVER</h1><span id="st">…</span></div>
<div class="row" style="margin-top:8px">
<button data-api="start">Bật</button><button data-api="restart">Khởi động lại</button><button data-api="save">Lưu</button><button data-api="stop">Tắt</button>
<span id="msg"></span></div>
<div id="stats" style="margin-top:8px"></div>
<nav id="nav"></nav>
<section id="s0" class="on">
<h2>Nhật ký</h2><pre id="log"></pre>
<h2>Lệnh</h2>
<form id="f" class="row"><input id="cmd" placeholder="vd: list, say xin chao, time set day" autocomplete="off"><button>Gửi</button></form>
<pre id="out"></pre>
<div class="row" id="quick"></div>
</section>
<section id="s1">
<h2>Thành viên</h2>
<form id="pf" class="row"><input id="name" placeholder="tên người chơi" maxlength="16"><button>Thêm vào bảng</button></form>
<table><tbody id="players"></tbody></table>
</section>
<section id="s2"><h2>Cài đặt (áp dụng khi khởi động lại)</h2><form id="sf">
<label>Tự động lưu <input type="checkbox" name="autosave"></label>
<label>Lưu mỗi (phút) <input type="number" name="autosaveMinutes" min="5" max="120"></label>
<label>Tự tắt khi vắng (phút) <input type="number" name="idleMinutes" min="5" max="720"></label>
<label>Độ khó <select name="difficulty"><option>peaceful</option><option>easy</option><option>normal</option><option>hard</option></select></label>
<label>Số người tối đa <input type="number" name="maxPlayers" min="1" max="20"></label>
<label>Tầm nhìn (chunk) <input type="number" name="viewDistance" min="4" max="16"></label>
<label>Tầm mô phỏng <input type="number" name="simulationDistance" min="4" max="12"></label>
<label>Dòng giới thiệu <input type="text" name="motd" maxlength="59"></label>
<label>Chỉ người trong danh sách <input type="checkbox" name="whitelist"></label>
<button>Lưu cài đặt</button></form></section>
<section id="s3"><h2>Sao lưu</h2><table><tbody id="backups"></tbody></table></section>
<section id="s4"><h2>Mod đang chạy</h2><pre id="mods"></pre></section>
<script>
var $=function(i){return document.getElementById(i)};
var extra=[],running=false,ready=false;
function key(){var k=localStorage.getItem('mckey');if(!k){k=prompt('Khóa quản trị:')||'';if(k)localStorage.setItem('mckey',k.trim())}return (k||'').trim()}
async function api(path,body,method){
  var r=await fetch('/api/'+path,{method:method||(body?'POST':'GET'),headers:{'x-admin-key':key(),'content-type':'application/json'},body:body?JSON.stringify(body):undefined});
  if(r.status===401){localStorage.removeItem('mckey');throw new Error('Sai khóa, tải lại trang')}
  var j=await r.json();if(!r.ok)throw new Error(j.error||r.status);return j}
async function status(){
  var s=await (await fetch('/api/status')).json();running=s.running;ready=s.ready;
  $('st').textContent=(s.ready?'● ĐANG CHẠY':s.running?'◐ ĐANG KHỞI ĐỘNG':'○ ĐÃ TẮT')+' · '+s.players+' người · '+(s.address||'')+(s.lastSaveAt?' · lưu '+new Date(s.lastSaveAt).toLocaleTimeString('vi-VN'):'')}
async function log(){
  if(!running){return}
  var j=await api('log'),el=$('log'),end=el.scrollHeight-el.scrollTop-el.clientHeight<40;
  if(el.textContent!==j.log){el.textContent=j.log;if(end)el.scrollTop=el.scrollHeight}}
async function command(c){
  try{var j=await api('cmd',{cmd:c});$('out').textContent='> '+c+'\\n'+(j.output||'(xong)')}catch(e){$('out').textContent=e.message}
  players()}
function btn(label,fn){var b=document.createElement('button');b.textContent=label;b.onclick=fn;return b}
async function players(){
  if(!ready)return;
  var j=await api('players'),names={};
  j.known.concat(j.online,j.ops,j.banned,extra).forEach(function(n){names[n]=1});
  var t=$('players');t.textContent='';
  Object.keys(names).sort().forEach(function(n){
    var on=j.online.indexOf(n)>=0,op=j.ops.indexOf(n)>=0,ban=j.banned.indexOf(n)>=0;
    var tr=t.insertRow(),a=tr.insertCell(),b=tr.insertCell();
    a.textContent=(on?'● ':'○ ')+n+(op?'  [QUẢN TRỊ]':'')+(ban?'  [CẤM]':'');
    b.appendChild(btn(op?'Bỏ quyền':'Trao quyền',function(){if(op||confirm('Trao toàn quyền quản trị cho '+n+'? Server không kiểm bản quyền nên ai mạo tên này cũng có quyền.'))command((op?'deop ':'op ')+n)}));
    if(on)b.appendChild(btn('Mời ra',function(){command('kick '+n)}));
    b.appendChild(btn(ban?'Bỏ cấm':'Cấm',function(){if(ban||confirm('Cấm '+n+'?'))command((ban?'pardon ':'ban ')+n)}))})}
document.querySelectorAll('[data-api]').forEach(function(b){b.onclick=async function(){
  var a=b.dataset.api;if(a==='stop'&&!confirm('Lưu và tắt server?'))return;
  b.disabled=true;$('msg').textContent='Đang xử lý…';
  try{await api(a,null,'POST');$('msg').textContent='Xong'}catch(e){$('msg').textContent=e.message}
  b.disabled=false;status()}});
$('f').onsubmit=function(e){e.preventDefault();var c=$('cmd').value.trim().replace(/^\\//,'');if(c){command(c);$('cmd').value=''}};
$('pf').onsubmit=function(e){e.preventDefault();var n=$('name').value.trim();if(/^\\w{3,16}$/.test(n)){extra.push(n);$('name').value='';players()}};
var tab=0;
['Điều khiển','Người chơi','Cài đặt','Sao lưu','Mod'].forEach(function(name,i){var b=btn(name,function(){tab=i;
  document.querySelectorAll('section').forEach(function(s,k){s.className=k===i?'on':''});
  document.querySelectorAll('#nav button').forEach(function(x,k){x.className=k===i?'on':''});open(i)});if(!i)b.className='on';$('nav').appendChild(b)});
[['Trời sáng','time set day'],['Hết mưa','weather clear'],['Giữ đồ: bật','gamerule keep_inventory true'],['Giữ đồ: tắt','gamerule keep_inventory false'],['Ai đang chơi','list'],['TPS','tick query']].forEach(function(q){$('quick').appendChild(btn(q[0],function(){command(q[1])}))});
async function open(i){try{
  if(i===1)await players();
  if(i===2){var s=await api('settings');Array.prototype.forEach.call($('sf').elements,function(e){if(!e.name)return;if(e.type==='checkbox')e.checked=s[e.name];else e.value=s[e.name]})}
  if(i===3)await backups();
  if(i===4){$('mods').textContent=running?(await api('mods')).mods.join('\n'):'Server đang tắt'}
}catch(e){$('msg').textContent=e.message}}
async function backups(){
  var j=await api('backups'),t=$('backups');t.textContent='';
  j.backups.forEach(function(x){
    var tr=t.insertRow(),a=tr.insertCell(),c=tr.insertCell();
    a.textContent=(x.key===j.current?'● ':'○ ')+new Date(x.at).toLocaleString('vi-VN')+'  '+(x.size/1048576).toFixed(0)+' MB';
    c.appendChild(btn('Tải về',function(){download(x.key)}));
    c.appendChild(btn('Khôi phục',function(){if(confirm('Lần bật sau sẽ dùng thế giới của bản này. Tiếp tục?'))act('restore',x.key)}));
    c.appendChild(btn('Xóa',function(){if(confirm('Xóa hẳn bản lưu này?'))act('delete',x.key)}))})}
async function act(action,k){try{await api('backups',{action:action,key:k});$('msg').textContent='Xong';await backups()}catch(e){$('msg').textContent=e.message}}
async function download(k){$('msg').textContent='Đang tải…';
  var r=await fetch('/api/backups?download='+encodeURIComponent(k),{headers:{'x-admin-key':key()}});
  if(!r.ok){$('msg').textContent='Lỗi tải';return}
  var a=document.createElement('a');a.href=URL.createObjectURL(await r.blob());a.download=k.split('/')[1];a.click();URL.revokeObjectURL(a.href);$('msg').textContent='Xong'}
$('sf').onsubmit=async function(e){e.preventDefault();var s={};Array.prototype.forEach.call(e.target.elements,function(x){if(!x.name)return;s[x.name]=x.type==='checkbox'?x.checked:x.type==='number'?Number(x.value):x.value});
  try{await api('settings',s);$('msg').textContent='Đã lưu cài đặt, bấm Khởi động lại để áp dụng'}catch(err){$('msg').textContent=err.message}};
async function stats(){if(!ready){$('stats').textContent='';return}var s=await api('stats');var m=/Average time per tick: ([\d.]+)ms/.exec(s.tick);
  $('stats').textContent='CPU '+s.load+'/'+s.cpus+' · RAM '+s.ramGB+'/'+s.ramTotalGB+' GB'+(m?' · tick '+m[1]+' ms (mượt khi dưới 50)':'')}
loop(stats,5000);
function loop(fn,ms){(async function run(){try{if(!document.hidden)await fn()}catch(e){$('msg').textContent=e.message}setTimeout(run,ms)})()}
key();loop(status,4000);loop(log,1000);loop(players,10000);
</script></body></html>`;
