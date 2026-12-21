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
#out{height:auto;max-height:18vh;min-height:34px}
table{width:100%;border-collapse:collapse}td{border-bottom:1px solid #444;padding:4px 0}
td:last-child{text-align:right}td button{padding:2px 8px;margin-left:4px}
</style></head><body>
<div class="row" style="justify-content:space-between"><h1>QUẢN TRỊ SERVER</h1><span id="st">…</span></div>
<div class="row" style="margin-top:8px">
<button data-api="start">Bật</button><button data-api="save">Lưu</button><button data-api="stop">Tắt</button>
<span id="msg"></span></div>
<h2>Nhật ký</h2><pre id="log"></pre>
<h2>Lệnh</h2>
<form id="f" class="row"><input id="cmd" placeholder="vd: list, say xin chao, time set day" autocomplete="off"><button>Gửi</button></form>
<pre id="out"></pre>
<h2>Thành viên</h2>
<form id="pf" class="row"><input id="name" placeholder="tên người chơi" maxlength="16"><button>Thêm vào bảng</button></form>
<table><tbody id="players"></tbody></table>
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
function loop(fn,ms){(async function run(){try{if(!document.hidden)await fn()}catch(e){$('msg').textContent=e.message}setTimeout(run,ms)})()}
key();loop(status,4000);loop(log,2000);loop(players,10000);
</script></body></html>`;
