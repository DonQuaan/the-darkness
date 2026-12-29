/**
 * Đường hầm có mạng xấu, để client Minecraft thật đi qua trong máy thử. Chạy đúng mã src/duongham.ts bằng Node.
 *   dựng: esbuild tools/thu_ham/ham_xau.ts --bundle --platform=node --format=cjs --outfile=.ai-tmp/ham_xau.cjs
 *   chạy: node ham_xau.cjs [cu]     "cu" = kiểu đường hầm 1.5.1. Client đặt DUONGHAM_URL=ws://127.0.0.1:8765/play, game ở cổng 25565 (đổi bằng GAME=)
 * Phá mạng qua cổng 8767:  /tocdo?kb=300 (0 = không hạn)   /kep (kẹt mọi kết nối đang mở, kết nối mới vẫn chạy)   /mat?giay=20   /cat   /so (hàng đợi từ lần hỏi trước)
 */
import http from "node:http";
import net from "node:net";
import { WebSocketServer } from "ws";
import { KIEU, SoPhien, type Dau, type Noi } from "../../src/duongham";

const CU = process.argv.includes("cu"), GAME = Number(process.env.GAME ?? 25565);
const ghi = (s: string) => console.log(new Date().toISOString().slice(11, 23), s);

function noiGame(dau: Dau): Noi {
	const s = net.connect(GAME, "127.0.0.1");
	s.setNoDelay(true);
	let mo = true;
	const dong = () => { if (mo) { mo = false; dau.dong(); s.destroy(); ghi("phia game dong"); } };
	s.on("data", async (b) => { s.pause(); dau.send(new Uint8Array(b)); await dau.cho(); s.resume(); });
	s.on("close", dong);
	s.on("error", dong);
	return { nhan: (b) => { if (mo) s.write(b); }, dong };
}
const so = new SoPhien(noiGame);
new WebSocketServer({ port: 8766, host: "127.0.0.1", perMessageDeflate: false, handleProtocols: (p) => (!CU && p.has(KIEU) ? KIEU : false) }).on("connection", (w) => {
	w.binaryType = "arraybuffer";
	ghi("mo WebSocket kieu " + (w.protocol || "cu"));
	const ws = w as unknown as WebSocket;
	if (w.protocol === KIEU) return so.vao(ws);
	const noi = noiGame({ send: (b) => ws.send(b), cho: async () => undefined, dong: () => ws.close(1000) });
	w.on("message", (d: ArrayBuffer) => noi.nhan(new Uint8Array(d)));
	w.on("close", () => noi.dong());
	w.on("error", () => noi.dong());
});

interface Mach { a: net.Socket; b: net.Socket; kep: boolean; hang: Buffer[]; ton: number }
const ds = new Set<Mach>();
let kb = 0, mat = 0, max = 0, tong = 0, lan = 0, byte = 0;
net.createServer((a) => {
	const m: Mach = { a, b: net.connect(8766, "127.0.0.1"), kep: false, hang: [], ton: 0 };
	ds.add(m);
	a.setNoDelay(true);
	m.b.setNoDelay(true);
	const im = () => m.kep || Date.now() < mat;
	a.on("data", (d) => { if (!im()) m.b.write(d); else choLen.push(d); });
	const choLen: Buffer[] = [];
	m.b.on("data", (d) => { m.hang.push(d); m.ton += d.length; });
	const nhip = setInterval(() => {
		if (im()) return;
		while (choLen.length) m.b.write(choLen.shift()!);
		let han = kb ? kb * 10 : Infinity; // byte trong 10 ms
		while (m.hang.length && han > 0) {
			const d = m.hang[0]!, n = Math.min(d.length, han);
			a.write(d.subarray(0, n));
			han -= n; m.ton -= n; byte += n;
			if (n === d.length) m.hang.shift(); else m.hang[0] = d.subarray(n);
		}
	}, 10);
	const dong = () => { if (m.kep) return; clearInterval(nhip); ds.delete(m); a.destroy(); m.b.destroy(); };
	for (const s of [a, m.b]) { s.on("close", dong); s.on("error", dong); }
}).listen(8765, "127.0.0.1");
setInterval(() => { for (const m of ds) if (!m.kep) { max = Math.max(max, m.ton); tong += m.ton; lan++; } }, 100);

http.createServer((q, r) => {
	const u = new URL(q.url!, "http://x"), v = u.pathname;
	if (v === "/tocdo") kb = Number(u.searchParams.get("kb"));
	else if (v === "/kep") for (const m of ds) m.kep = true;
	else if (v === "/mat") mat = Date.now() + Number(u.searchParams.get("giay")) * 1000;
	else if (v === "/cat") for (const m of ds) m.a.resetAndDestroy();
	else if (v !== "/so") return void r.writeHead(404).end();
	const tb = lan ? tong / lan : 0;
	const o = { ketNoi: ds.size, daGuiKB: Math.round(byte / 1000), hangDoiTbKB: Math.round(tb / 1000), hangDoiMaxKB: Math.round(max / 1000), ...(kb ? { doiTbGiay: +(tb / 1000 / kb).toFixed(2), doiMaxGiay: +(max / 1000 / kb).toFixed(2) } : {}) };
	max = tong = lan = byte = 0;
	ghi(v + u.search + " " + JSON.stringify(o));
	r.end(JSON.stringify(o) + "\n");
}).listen(8767, "127.0.0.1");
