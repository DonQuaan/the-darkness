// Đi thử đường vào game của một Worker đang chạy như máy người chơi xem danh sách server: WebSocket -> Worker -> cổng Minecraft. Chỉ hỏi trạng thái, không vào game,
// không đánh thức server. Server chưa sẵn sàng thì Worker tự trả lời thay, tính là hỏng vì chưa tới được game.  node tools/thu_vao.mjs https://<worker>   mã 0: nhận đủ trạng thái và ping; 1: hỏng
const w = new WebSocket(process.argv[2].replace(/^http/, "ws") + "/play?goi=du");
const het = (ma, chu) => { console.log(`${ma ? "HONG" : "DAT "} duong vao game: ${chu}`); process.exit(ma); };
setTimeout(() => het(1, "qua 15 giay khong xong"), 15000);
const goi = (id, than = Buffer.alloc(0)) => Buffer.concat([Buffer.from([than.length + 1, id]), than]);
const so = (b, i) => { let n = 0, k = 0; for (;; k++) { if (i + k >= b.length) return null; n |= (b[i + k] & 127) << (7 * k); if (b[i + k] < 128) return [n, i + k + 1]; } };
const PING = Buffer.from("thu-vao!"), t0 = Date.now();
let b = Buffer.alloc(0), ten = "", tuTra = false;
w.binaryType = "arraybuffer";
w.onerror = () => het(1, "khong mo duoc WebSocket");
w.onclose = (e) => het(1, "bi dong som, ma " + e.code);
w.onopen = () => w.send(Buffer.concat([goi(0, Buffer.concat([Buffer.from([0]), Buffer.from([7]), Buffer.from("thu.vao"), Buffer.from([0x63, 0xdd, 1])])), goi(0)]));
w.onmessage = (e) => {
	b = Buffer.concat([b, Buffer.from(e.data)]);
	const d = so(b, 0);
	if (!d || b.length < d[1] + d[0]) return;
	const than = b.subarray(d[1], d[1] + d[0]); b = b.subarray(d[1] + d[0]);
	if (!ten) {
		const chu = so(than, 1);
		try {
			const s = JSON.parse(than.subarray(chu[1], chu[1] + chu[0]).toString("utf8"));
			tuTra = s.version.protocol === 0; // Worker trả lại đúng số 0 mình gửi, game trả số của nó
			ten = `${s.version.name}, ${s.players.online}/${s.players.max} nguoi`;
		} catch { het(1, "trang thai khong doc duoc"); }
		return w.send(goi(1, PING));
	}
	w.onclose = null;
	if (tuTra) het(1, "Worker tu tra loi, chua toi game (server chua san sang)");
	het(than[0] === 1 && than.subarray(1).equals(PING) ? 0 : 1, `${ten}, xong sau ${Date.now() - t0} ms`);
};
